import { signedPayment } from "./payments.js";
import { limiter, seededRandom, sleep } from "./util.js";
import { latencySummary } from "./metrics.js";
import { ApiError } from "./api.js";

/**
 * Drives the complete order workflow through public HTTP endpoints only:
 * actor provisioning is done before construction, then order creation, signed
 * payment, restaurant acceptance and preparation, rider heartbeats, offer
 * polling/acceptance, pickup and delivery. Every counter in the report comes
 * from observed HTTP outcomes; unfinished work is reported as unfinished.
 */
export class Simulation {

	constructor({ api, config, actors, metrics, startedAt = new Date() }) {
		this.api = api;
		this.config = config;
		this.actors = actors;
		this.metrics = metrics;
		this.random = seededRandom(config.seed);
		this.runId = config.benchmarkRunId ?? crypto.randomUUID();
		this.startedAt = startedAt;
		this.orders = new Map();
		this.riders = new Map(actors.riders.map((rider, index) => [rider.id, {
			...rider,
			index,
			active: 0,
			delivered: 0,
			ignoring: this.random() < config.ignoreOfferRatio,
			offline: this.random() < config.offlineRiderRatio,
			rejectedOffers: 0,
			maxObservedActive: 0,
			heartbeatInFlight: false,
			pollInFlight: false,
			lastHeartbeatStartedAt: null,
			missedHeartbeats: 0
		}]));
		this.offers = { observed: 0, accepted: 0, rejected: 0, ignored: 0, stale: 0 };
		this.offerConflicts = [];
		this.unexpectedErrors = [];
		this.capacityViolations = 0;
		this.counterInconsistencies = 0;
		this.terminalAssignmentViolations = 0;
		this.producedOrders = 0;
		this.failedSubmissions = 0;
		this.createdCount = 0;
		this.assignedCount = 0;
		this.peakBacklog = 0;
		this.peakActiveAssignments = 0;
		this.submissionWindowSeconds = 0;
		this.stopped = false;
		this.inflight = new Set();
		this.handledOffers = new Set();
		this.heartbeatTimer = null;
		this.riderTimers = new Set();
		this.heartbeatBatchRunning = false;
		this.heartbeatEvents = [];
		this.submitLimiter = limiter(config.submitConcurrency ?? 32);
		this.heartbeatLimiter = limiter(config.heartbeatConcurrency ?? 32);
		this.pollLimiter = limiter(config.pollConcurrency ?? 32);
		this.readyLimiter = limiter(config.readyConcurrency ?? 16);
		this.scheduling = {
			scheduledRequests: 0,
			startedRequests: 0,
			completedRequests: 0,
			outstandingRequests: 0,
			maxOutstandingRequests: 0,
			overlappingHeartbeatBatches: 0,
			missedHeartbeatDeadlines: 0,
			heartbeatDelaysMs: [],
			heartbeatIntervalsMs: []
		};
	}

	async run() {
		if (this.config.staggerHeartbeats) {
			this.startStaggeredHeartbeats();
		} else {
			const intervalMs = this.config.locationIntervalMs;
			const firstDueAtMs = Date.now();
			let tick = 1;
			this.heartbeatTimer = setInterval(() => {
				if (this.stopped) {
					return;
				}
				const dueAtMs = firstDueAtMs + tick * intervalMs;
				tick++;
				this.track(this.heartbeatOnce(dueAtMs));
			}, intervalMs);
			await this.heartbeatOnce(firstDueAtMs);
		}
		for (const rider of this.riders.values()) {
			this.track(this.riderLoop(rider));
		}
		await this.produceOrders();
		await this.awaitCompletion();
		await this.stop();
		await this.verifyFinalRiderState();
		return this.report();
	}

	track(promise) {
		const tracked = Promise.resolve(promise).catch(() => undefined).finally(() => this.inflight.delete(tracked));
		this.inflight.add(tracked);
		return tracked;
	}

	async stop() {
		this.stopped = true;
		clearInterval(this.heartbeatTimer);
		this.heartbeatTimer = null;
		for (const timer of this.riderTimers) {
			clearTimeout(timer);
			clearInterval(timer);
		}
		this.riderTimers.clear();
		await Promise.allSettled([...this.inflight]);
	}

	recordRequestStart() {
		this.scheduling.startedRequests++;
		this.scheduling.outstandingRequests++;
		if (this.scheduling.outstandingRequests > this.scheduling.maxOutstandingRequests) {
			this.scheduling.maxOutstandingRequests = this.scheduling.outstandingRequests;
		}
	}

	recordRequestEnd() {
		this.scheduling.completedRequests++;
		this.scheduling.outstandingRequests = Math.max(0, this.scheduling.outstandingRequests - 1);
	}

	totalQueued() {
		return this.submitLimiter.stats().queued
			+ this.heartbeatLimiter.stats().queued
			+ this.pollLimiter.stats().queued
			+ this.readyLimiter.stats().queued;
	}

	// ---------------------------------------------------------------- orders

	async produceOrders() {
		const intervalMs = 1000 / this.config.arrivalRate;
		const started = Date.now();
		let firstLaunch = null;
		let lastLaunch = null;
		for (let index = 0; index < this.config.orders; index++) {
			const due = started + index * intervalMs;
			await sleep(Math.max(0, due - Date.now()));
			firstLaunch ??= Date.now();
			lastLaunch = Date.now();
			this.producedOrders++;
			this.track(this.submitLimiter(() => this.submitOrder(index)));
		}
		this.submissionWindowSeconds = firstLaunch === null ? 0
			: Math.round((lastLaunch - firstLaunch) / 100) / 10;
	}

	async submitOrder(index) {
		const customer = this.actors.customers[index % this.actors.customers.length];
		const restaurant = this.actors.restaurants[index % this.actors.restaurants.length];
		const deliveryLat = this.config.nearLat + (this.random() - 0.5) * 0.02;
		const deliveryLng = this.config.nearLng + (this.random() - 0.5) * 0.02;
		const total = 100 + (index % 5) * 10;
		let order;
		try {
			const created = await this.api.post("createOrder", "/api/orders", {
				token: customer.token,
				headers: { "Idempotency-Key": crypto.randomUUID() },
				body: {
					restaurant_id: restaurant.id,
					total: total.toFixed(2),
					delivery_lat: deliveryLat,
					delivery_lng: deliveryLng,
					delivery_address: "Simulated delivery address"
				}
			});
			order = {
				id: created.body.id,
				index,
				customerId: customer.id,
				restaurantId: restaurant.id,
				total: total.toFixed(2),
				created: true,
				paid: false,
				accepted: false,
				ready: false,
				assigned: false,
				pickedUp: false,
				delivered: false,
				cancelled: false,
				assignmentIds: new Set(),
				lastError: null
			};
			this.orders.set(order.id, order);
			this.createdCount++;
			this.peakBacklog = Math.max(this.peakBacklog, this.createdCount - this.assignedCount);

			const payment = signedPayment({
				eventId: `${this.runId}-payment-${index}`,
				orderId: order.id,
				amount: total
			}, this.config.webhookSecret);
			await this.api.post("paymentWebhook", "/api/payments/webhook", {
				rawBody: payment.body,
				headers: { "X-Signature": payment.signature }
			});
			order.paid = true;

			await this.api.post("acceptOrder", `/api/orders/${order.id}/status`, {
				token: restaurant.token,
				body: { status: "ACCEPTED" }
			});
			order.accepted = true;
			this.track(sleep(this.config.prepDelayMs).then(() => this.markReady(order, restaurant)));
		}
		catch (error) {
			if (order) {
				order.lastError = describe(error);
			}
			else {
				this.failedSubmissions++;
			}
		}
	}

	async markReady(order, restaurant) {
		if (this.stopped && !order.accepted) {
			return;
		}
		try {
			await this.api.post("readyOrder", `/api/orders/${order.id}/status`, {
				token: restaurant.token,
				body: { status: "READY" }
			});
			order.ready = true;
		}
		catch (error) {
			order.lastError = describe(error);
		}
	}

	// ---------------------------------------------------------------- riders

	startStaggeredHeartbeats() {
		const riders = [...this.riders.values()].filter(rider => !rider.offline);
		const intervalMs = this.config.locationIntervalMs;
		const stepMs = riders.length > 0 ? intervalMs / riders.length : 0;
		const startedAtMs = Date.now();
		for (let i = 0; i < riders.length; i++) {
			const rider = riders[i];
			const offsetMs = Math.round(i * stepMs);
			const firstDueAtMs = startedAtMs + offsetMs;
			const initialTimer = setTimeout(() => {
				if (this.stopped) {
					return;
				}
				this.track(this.sendRiderHeartbeat(rider, firstDueAtMs));
				let tick = 1;
				const recurring = setInterval(() => {
					if (this.stopped) {
						return;
					}
					this.track(this.sendRiderHeartbeat(rider, firstDueAtMs + tick * intervalMs));
					tick++;
				}, intervalMs);
				this.riderTimers.add(recurring);
			}, offsetMs);
			this.riderTimers.add(initialTimer);
		}
	}

	async heartbeatOnce(dueAtMs = Date.now()) {
		if (this.stopped) {
			return;
		}
		if (this.heartbeatBatchRunning) {
			this.scheduling.overlappingHeartbeatBatches++;
			const missed = [...this.riders.values()].filter(rider => !rider.offline && rider.heartbeatInFlight);
			this.scheduling.missedHeartbeatDeadlines += missed.length;
			for (const rider of missed) {
				this.heartbeatEvents.push({
					kind: "missed_in_flight",
					rider_index: rider.index,
					scheduled_at: new Date(dueAtMs).toISOString(),
					observed_at: new Date().toISOString(),
					previous_started_at: rider.lastHeartbeatStartedAt === null
						? null : new Date(rider.lastHeartbeatStartedAt).toISOString()
				});
			}
			return;
		}
		this.heartbeatBatchRunning = true;
		try {
			await Promise.all([...this.riders.values()].filter(rider => !rider.offline)
				.map(rider => this.sendRiderHeartbeat(rider, dueAtMs)));
		}
		finally {
			this.heartbeatBatchRunning = false;
		}
	}

	async sendRiderHeartbeat(rider, dueAtMs) {
		if (this.stopped) {
			return;
		}
		if (rider.heartbeatInFlight) {
			this.scheduling.missedHeartbeatDeadlines++;
			rider.missedHeartbeats++;
			this.heartbeatEvents.push({
				kind: "missed_in_flight",
				rider_index: rider.index,
				scheduled_at: new Date(dueAtMs).toISOString(),
				observed_at: new Date().toISOString(),
				previous_started_at: rider.lastHeartbeatStartedAt === null
					? null : new Date(rider.lastHeartbeatStartedAt).toISOString()
			});
			return;
		}
		this.scheduling.scheduledRequests++;
		rider.heartbeatInFlight = true;
		let startedAt = null;
		let completedAt = null;
		let durationMs = null;
		let outcome = "not_started";
		try {
			await this.heartbeatLimiter(async () => {
				if (this.stopped) {
					return;
				}
				startedAt = Date.now();
				this.scheduling.heartbeatDelaysMs.push(Math.max(0, startedAt - dueAtMs));
				if (rider.lastHeartbeatStartedAt !== null) {
					this.scheduling.heartbeatIntervalsMs.push(startedAt - rider.lastHeartbeatStartedAt);
				}
				rider.lastHeartbeatStartedAt = startedAt;
				const startedMonotonic = performance.now();
				outcome = "network";
				this.recordRequestStart();
				try {
					const response = await this.api.post("heartbeat", `/api/riders/${rider.id}/location`, {
						token: rider.token,
						body: {
							lat: this.config.nearLat + (this.random() - 0.5) * 0.01,
							lng: this.config.nearLng + (this.random() - 0.5) * 0.01
						}
					});
					outcome = response.status ?? 200;
				}
				catch (error) {
					// Metrics records the failure; dispatch simply treats the rider as stale.
					outcome = error instanceof ApiError ? error.status : "network";
				}
				finally {
					completedAt = Date.now();
					durationMs = Math.round((performance.now() - startedMonotonic) * 100) / 100;
					this.recordRequestEnd();
				}
			});
		}
		finally {
			if (startedAt !== null && completedAt !== null) {
				this.heartbeatEvents.push({
					kind: "sent",
					rider_index: rider.index,
					scheduled_at: new Date(dueAtMs).toISOString(),
					started_at: new Date(startedAt).toISOString(),
					completed_at: new Date(completedAt).toISOString(),
					start_delay_ms: Math.max(0, startedAt - dueAtMs),
					request_ms: durationMs,
					outcome
				});
			}
			rider.heartbeatInFlight = false;
		}
	}

	async riderLoop(rider) {
		while (!this.stopped) {
			if (!rider.offline && !rider.pollInFlight) {
				await this.pollOffers(rider);
			}
			await sleep(this.config.pollIntervalMs);
		}
	}

	async pollOffers(rider) {
		if (rider.pollInFlight) {
			return;
		}
		rider.pollInFlight = true;
		let offers;
		try {
			this.scheduling.scheduledRequests++;
			offers = await this.pollLimiter(async () => {
				this.recordRequestStart();
				try {
					return (await this.api.get("listOffers", `/api/riders/${rider.id}/offers`, {
						token: rider.token
					})).body.offers ?? [];
				}
				finally {
					this.recordRequestEnd();
				}
			});
		}
		catch {
			return;
		}
		finally {
			rider.pollInFlight = false;
		}
		for (const offer of offers) {
			if (this.handledOffers.has(offer.offer_id) || rider.active >= rider.capacity) {
				continue;
			}
			this.handledOffers.add(offer.offer_id);
			this.offers.observed++;
			// The shared evaluation database retains unfinished orders from earlier
			// runs. Accepting their offers would consume capacity without delivering
			// anything this run can account for, so leave them to expire.
			const order = this.orders.get(offer.order_id);
			if (!order) {
				this.offers.stale++;
				continue;
			}
			if (rider.ignoring) {
				this.offers.ignored++;
				continue;
			}
			const queuedAt = Date.now();
			let startedAt = null;
			try {
				const accepted = await this.submitLimiter(() => {
					startedAt = Date.now();
					return this.api.post("acceptOffer",
						`/api/riders/${rider.id}/offers/${offer.offer_id}/accept`, {
							token: rider.token,
							body: {}
						});
				});
				this.offers.accepted++;
				rider.active++;
				this.peakActiveAssignments = Math.max(this.peakActiveAssignments,
					[...this.riders.values()].reduce((total, each) => total + each.active, 0));
				rider.maxObservedActive = Math.max(rider.maxObservedActive, rider.active);
				if (accepted.body.active_assignments > accepted.body.capacity) {
					this.capacityViolations++;
				}
				order.assigned = true;
				this.assignedCount++;
				order.assignmentIds.add(accepted.body.assignment_id);
				if (this.config.completeDeliveries) {
					this.track(this.deliverOrder(order, rider));
				}
			}
			catch (error) {
				rider.rejectedOffers++;
				if (error instanceof ApiError && error.status === 409) {
					this.offerConflicts.push({
						offer_id: safeDiagnosticValue(offer.offer_id, /^[0-9a-f-]{36}$/i),
						request_id: safeDiagnosticValue(error.body?.request_id, /^[A-Za-z0-9._-]{1,128}$/),
						code: safeDiagnosticValue(error.code(), /^[A-Z][A-Z0-9_]{0,63}$/),
						queued_at: queuedAt,
						started_at: startedAt,
						completed_at: Date.now()
					});
				}
				if (error instanceof ApiError && (error.status === 404 || error.status === 409)) {
					this.offers.rejected++;
				}
				else if (error instanceof ApiError) {
					this.unexpectedErrors.push({ operation: error.operation, status: error.status,
						code: error.code(), details: error.body?.details ?? null, message: error.message });
				}
				else {
					this.unexpectedErrors.push({ operation: "acceptOffer", status: null,
						code: error.name, message: error.message });
				}
				// Other failures are already recorded by the API metrics; the poller
				// keeps running so one bad response cannot stop a rider.
			}
		}
	}

	async deliverOrder(order, rider) {
		try {
			const ready = await this.awaitReady(order, rider);
			if (!ready) {
				return;
			}
			await this.api.post("pickupOrder", `/api/orders/${order.id}/status`, {
				token: rider.token,
				body: { status: "PICKED_UP" }
			});
			order.pickedUp = true;
			await this.api.post("deliverOrder", `/api/orders/${order.id}/status`, {
				token: rider.token,
				body: { status: "DELIVERED" }
			});
			order.delivered = true;
			rider.delivered++;
			rider.active--;
		}
		catch (error) {
			order.lastError = describe(error);
		}
	}

	async awaitReady(order, rider) {
		const deadline = Date.now() + this.config.timeoutSeconds * 1000;
		const pollDelayMs = this.config.readyPollIntervalMs ?? 300;
		while (!this.stopped && Date.now() < deadline) {
			try {
				this.scheduling.scheduledRequests++;
				const { body } = await this.readyLimiter(async () => {
					this.recordRequestStart();
					try {
						return await this.api.get("getOrder", `/api/orders/${order.id}`, {
							token: rider.token
						});
					}
					finally {
						this.recordRequestEnd();
					}
				});
				if (body.status === "READY") {
					return true;
				}
				if (body.status === "DELIVERED" || body.status === "CANCELLED") {
					order.cancelled = body.status === "CANCELLED";
					return false;
				}
			}
			catch {
				// Retry until the deadline; a transient read failure is not success.
			}
			await sleep(pollDelayMs);
		}
		return false;
	}

	// ------------------------------------------------------------- completion

	async awaitCompletion() {
		const deadline = Date.now() + this.config.timeoutSeconds * 1000;
		while (Date.now() < deadline) {
			await sleep(250);
			if (this.producedOrders === this.config.orders && this.allTerminal()) {
				return;
			}
			if (this.stopped) {
				return;
			}
		}
	}

	allTerminal() {
		if (this.orders.size + this.failedSubmissions < this.producedOrders) {
			return false;
		}
		return [...this.orders.values()].every(order => order.delivered || order.cancelled
			|| (!this.config.completeDeliveries && order.assigned)
			|| (order.lastError !== null && !order.assigned
				&& (!order.created || !order.paid || !order.accepted)));
	}

	async verifyFinalRiderState() {
		await Promise.all([...this.riders.values()].map(rider => this.pollLimiter(async () => {
			try {
				const { body } = await this.api.get("getRiderProfile", `/api/riders/${rider.id}`, {
					token: rider.token
				});
				if (body.active_assignments < 0 || body.active_assignments > body.capacity) {
					this.capacityViolations++;
				}
				if (body.active_assignments !== rider.active) {
					this.counterInconsistencies++;
				}
				if (body.active_assignments !== body.capacity - body.available_capacity) {
					this.counterInconsistencies++;
				}
			}
			catch {
				// The failure is already recorded by the API metrics.
			}
		})));
	}

	// ----------------------------------------------------------------- report

	report() {
		const orders = [...this.orders.values()];
		const count = predicate => orders.filter(predicate).length;
		const doubleAssignments = count(order => order.assignmentIds.size > 1);
		this.terminalAssignmentViolations = [...this.riders.values()].filter(rider => rider.active < 0).length;
		const submitted = this.producedOrders;
		const delivered = count(order => order.delivered);
		const integrity = {
			double_assignments: doubleAssignments,
			capacity_violations: this.capacityViolations,
			counter_inconsistencies: this.counterInconsistencies,
			terminal_assignment_violations: this.terminalAssignmentViolations
		};
		const integrityClean = Object.values(integrity).every(value => value === 0);
		const workflowComplete = this.config.completeDeliveries
			? delivered === this.config.orders
			: count(order => order.assigned) > 0;
		const finishedAt = new Date();
		return {
			scenario: this.config.scenario,
			run_id: this.runId,
			startup_state: this.config.startupState,
			application_version: this.config.appVersion,
			base_url: this.config.baseUrl,
			started_at: this.startedAt.toISOString(),
			finished_at: finishedAt.toISOString(),
			duration_seconds: Math.round((finishedAt - this.startedAt) / 100) / 10,
			config: publicConfig(this.config),
			actors: {
				riders: this.actors.riders.length,
				restaurants: this.actors.restaurants.length,
				customers: this.actors.customers.length
			},
			orders: {
				submitted,
				created: count(order => order.created),
				paid: count(order => order.paid),
				accepted: count(order => order.accepted),
				ready: count(order => order.ready),
				assigned: count(order => order.assigned),
				picked_up: count(order => order.pickedUp),
				delivered,
				cancelled: count(order => order.cancelled),
				awaiting_assignment: count(order => order.created && !order.assigned && !order.delivered
					&& !order.cancelled),
				not_created: submitted - count(order => order.created)
			},
			offers: this.offers,
			offer_conflicts: this.offerConflicts,
			workload: {
				submission_window_seconds: this.submissionWindowSeconds,
				peak_backlog: this.peakBacklog,
				final_backlog: this.createdCount - this.assignedCount,
				peak_active_assignments: this.peakActiveAssignments,
				total_rider_capacity: [...this.riders.values()]
					.reduce((total, rider) => total + rider.capacity, 0)
			},
			rejected_acceptances_by_rider: [...this.riders.values()]
				.reduce((total, rider) => total + rider.rejectedOffers, 0),
			ignoring_riders: [...this.riders.values()].filter(rider => rider.ignoring).length,
			offline_riders: [...this.riders.values()].filter(rider => rider.offline).length,
			unexpected_errors: this.unexpectedErrors,
			failures: this.metrics.failuresSummary(),
			latency_ms: this.metrics.summary(),
			external_http: this.metrics.requestStats((finishedAt - this.startedAt) / 1000),
			integrity,
			scheduling: {
				scheduled_requests: this.scheduling.scheduledRequests,
				started_requests: this.scheduling.startedRequests,
				completed_requests: this.scheduling.completedRequests,
				outstanding_requests: this.scheduling.outstandingRequests,
				max_outstanding_requests: this.scheduling.maxOutstandingRequests,
				queued_requests: this.totalQueued(),
				overlapping_heartbeat_batches: this.scheduling.overlappingHeartbeatBatches,
				missed_heartbeat_deadlines: this.scheduling.missedHeartbeatDeadlines,
				heartbeat_delay_ms: latencySummary(this.scheduling.heartbeatDelaysMs),
				heartbeat_interval_ms: latencySummary(this.scheduling.heartbeatIntervalsMs),
				heartbeat_events: this.heartbeatEvents,
				limiter_peaks: {
					submit: this.submitLimiter.stats(),
					heartbeat: this.heartbeatLimiter.stats(),
					poll: this.pollLimiter.stats(),
					ready: this.readyLimiter.stats()
				}
			},
			pending_orders: orders.filter(order => !order.delivered && !order.cancelled).slice(0, 20).map(order => ({
				id: order.id,
				ready: order.ready,
				assigned: order.assigned,
				picked_up: order.pickedUp,
				assignments: order.assignmentIds.size,
				last_error: order.lastError
			})),
			deadlines_met: this.scheduling.missedHeartbeatDeadlines === 0,
			passed: integrityClean && workflowComplete
				&& (!this.config.strictDeadlines
					|| (this.scheduling.missedHeartbeatDeadlines === 0 && this.metrics.failureCount() === 0)),
			pass_criteria: this.config.completeDeliveries
				? "all submitted orders delivered, integrity counters zero, and strict gates met when enabled"
				: "at least one order assigned, integrity counters zero, and strict gates met when enabled"
		};
	}
}

function safeDiagnosticValue(value, pattern) {
	return typeof value === "string" && pattern.test(value) ? value : null;
}

function publicConfig(config) {
	const { webhookSecret, ...visible } = config;
	return { ...visible, webhookSecret: webhookSecret ? "<redacted>" : "" };
}

function describe(error) {
	if (error instanceof ApiError) {
		return `${error.operation}: HTTP ${error.status}${error.code() ? ` (${error.code()})` : ""}`;
	}
	return `${error.name}: ${error.message}`;
}
