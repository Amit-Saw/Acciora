import test from "node:test";
import assert from "node:assert/strict";
import { Simulation } from "../lib/workflow.js";
import { ApiError } from "../lib/api.js";
import { Metrics } from "../lib/metrics.js";

function simulation(api) {
	return new Simulation({
		api,
		config: {
			pollIntervalMs: 1,
			completeDeliveries: false,
			timeoutSeconds: 1,
			prepDelayMs: 0,
			locationIntervalMs: 1000,
			seed: 1,
			ignoreOfferRatio: 0,
			offlineRiderRatio: 0
		},
		actors: { riders: [{ id: "rider-1", token: "t", capacity: 2 }], restaurants: [], customers: [] },
		metrics: { record() {} }
	});
}

test("final rider checks use bounded concurrency and inspect every response", async () => {
	let started = 0;
	let release;
	const gate = new Promise(resolve => { release = resolve; });
	const api = {
		async get() {
			started++;
			await gate;
			return { body: { active_assignments: 0, capacity: 2, available_capacity: 2 } };
		}
	};
	const sim = simulation(api);
	const rider = [...sim.riders.values()][0];
	sim.riders.set("rider-2", { ...rider, id: "rider-2" });

	const checks = sim.verifyFinalRiderState();
	try {
		await new Promise(resolve => setImmediate(resolve));
		assert.equal(started, 2, "one slow rider check must not block all later checks");
	} finally {
		release();
		await checks;
	}
	assert.equal(sim.capacityViolations, 0);
	assert.equal(sim.counterInconsistencies, 0);
});

test("offers from earlier runs do not consume rider capacity", async () => {
	let accepts = 0;
	const api = {
		async get() { return { body: { offers: [{ offer_id: "offer-1", order_id: "unknown-order" }] } }; },
		async post() { accepts++; return { body: {} }; }
	};
	const sim = simulation(api);
	const rider = [...sim.riders.values()][0];

	await sim.pollOffers(rider);

	assert.equal(accepts, 0);
	assert.equal(rider.active, 0);
	assert.equal(sim.offers.stale, 1);
});

test("offers for this run's orders are accepted and tracked", async () => {
	let accepts = 0;
	const api = {
		async get() { return { body: { offers: [{ offer_id: "offer-2", order_id: "order-1" }] } }; },
		async post() {
			accepts++;
			return { body: { assignment_id: "assignment-1", active_assignments: 1, capacity: 2 } };
		}
	};
	const sim = simulation(api);
	const rider = [...sim.riders.values()][0];
	const order = { assigned: false, assignmentIds: new Set() };
	sim.orders.set("order-1", order);

	await sim.pollOffers(rider);

	assert.equal(accepts, 1);
	assert.equal(rider.active, 1);
	assert.equal(order.assigned, true);
	assert.equal(sim.assignedCount, 1);
	assert.equal(sim.offers.stale, 0);
});

test("offer conflicts capture sanitized correlation and client timing without suppressing failures", async () => {
	const offerId = "a2321260-1411-4f64-8a3f-85627ea85580";
	const requestId = "a1f5070c-5b26-47b9-9ac0-f28dc6c6d7c7";
	const api = {
		async get() { return { body: { offers: [{ offer_id: offerId, order_id: "order-1" }] } }; },
		async post() {
			throw new ApiError("acceptOffer", 409, {
				code: "OFFER_EXPIRED", request_id: requestId, message: "must not be recorded"
			});
		}
	};
	const sim = simulation(api);
	sim.orders.set("order-1", { assigned: false, assignmentIds: new Set() });
	await sim.pollOffers([...sim.riders.values()][0]);
	assert.equal(sim.offers.rejected, 1);
	assert.equal(sim.offerConflicts.length, 1);
	const event = sim.offerConflicts[0];
	assert.equal(event.offer_id, offerId);
	assert.equal(event.request_id, requestId);
	assert.equal(event.code, "OFFER_EXPIRED");
	assert.ok(event.queued_at <= event.started_at && event.started_at <= event.completed_at);
	assert.equal(JSON.stringify(event).includes("must not be recorded"), false);
	sim.metrics = new Metrics();
	assert.deepEqual(sim.report().offer_conflicts, [event]);
});

test("offer conflict diagnostics reject malformed values from responses", async () => {
	const api = {
		async get() { return { body: { offers: [{ offer_id: "bad-offer", order_id: "order-1" }] } }; },
		async post() {
			throw new ApiError("acceptOffer", 409, { code: "unsafe\ncode", request_id: "unsafe\nid" });
		}
	};
	const sim = simulation(api);
	sim.orders.set("order-1", { assigned: false, assignmentIds: new Set() });
	await sim.pollOffers([...sim.riders.values()][0]);
	assert.equal(sim.offerConflicts[0].offer_id, null);
	assert.equal(sim.offerConflicts[0].request_id, null);
	assert.equal(sim.offerConflicts[0].code, null);
});

test("strict workload report fails when any HTTP request failed", () => {
	const metrics = new Metrics();
	metrics.record("acceptOffer", 10, 409);
	const sim = simulation({});
	sim.metrics = metrics;
	sim.config.strictDeadlines = true;
	sim.orders.set("order-1", { assigned: true, assignmentIds: new Set() });
	assert.equal(sim.report().passed, false);
	metrics.failures.clear();
	assert.equal(sim.report().passed, true);
});

test("overlapping heartbeat batches do not accumulate and missed deadlines are reported", async () => {
	let activeHeartbeats = 0;
	let maxActiveHeartbeats = 0;
	let releaseFirst;
	const firstStarted = new Promise(resolve => { releaseFirst = resolve; });
	let finishFirst;
	const firstBlocked = new Promise(resolve => { finishFirst = resolve; });
	let calls = 0;
	const api = {
		async get() { return { body: { offers: [] } }; },
		async post(op) {
			if (op === "heartbeat") {
				calls++;
				activeHeartbeats++;
				maxActiveHeartbeats = Math.max(maxActiveHeartbeats, activeHeartbeats);
				if (calls === 1) {
					releaseFirst();
					await firstBlocked;
				}
				activeHeartbeats--;
			}
			return { body: {} };
		}
	};
	const sim = simulation(api);
	const firstBatch = sim.heartbeatOnce(Date.now());
	await firstStarted;
	// Fire two more batches while the first is still running
	await sim.heartbeatOnce(Date.now());
	await sim.heartbeatOnce(Date.now());
	finishFirst();
	await firstBatch;

	assert.equal(maxActiveHeartbeats, 1);
	assert.equal(calls, 1);
	assert.equal(sim.scheduling.overlappingHeartbeatBatches, 2);
	assert.equal(sim.scheduling.missedHeartbeatDeadlines, 2);
});

test("rider does not issue overlapping duplicate offer polls", async () => {
	let activePolls = 0;
	let maxActivePolls = 0;
	let releasePoll;
	const blocked = new Promise(resolve => { releasePoll = resolve; });
	const api = {
		async get() {
			activePolls++;
			maxActivePolls = Math.max(maxActivePolls, activePolls);
			await blocked;
			activePolls--;
			return { body: { offers: [] } };
		},
		async post() { return { body: {} }; }
	};
	const sim = simulation(api);
	const rider = [...sim.riders.values()][0];

	const p1 = sim.pollOffers(rider);
	const p2 = sim.pollOffers(rider);
	releasePoll();
	await Promise.all([p1, p2]);

	assert.equal(maxActivePolls, 1);
	assert.equal(sim.scheduling.completedRequests, 1);
});

test("order acceptance is not starved when background offer polling limiter is saturated", async () => {
	let releasePoll;
	const pollBlocked = new Promise(resolve => { releasePoll = resolve; });
	let acceptCompleted = false;
	const api = {
		async get(op) {
			if (op === "listOffers") {
				await pollBlocked;
				return { body: { offers: [{ offer_id: "offer-9", order_id: "order-9" }] } };
			}
			return { body: {} };
		},
		async post(op) {
			if (op === "acceptOffer") {
				acceptCompleted = true;
				return { body: { assignment_id: "a-9", active_assignments: 1, capacity: 2 } };
			}
			return { body: {} };
		}
	};
	const sim = new Simulation({
		api,
		config: {
			pollIntervalMs: 100,
			completeDeliveries: false,
			timeoutSeconds: 1,
			prepDelayMs: 0,
			locationIntervalMs: 1000,
			pollConcurrency: 1,
			submitConcurrency: 2,
			seed: 1,
			ignoreOfferRatio: 0,
			offlineRiderRatio: 0
		},
		actors: { riders: [{ id: "rider-1", token: "t", capacity: 2 }], restaurants: [], customers: [] },
		metrics: { record() {}, failuresSummary() { return []; }, summary() { return {}; }, requestStats() { return {}; } }
	});
	// Saturate pollLimiter intentionally
	const hog = sim.pollLimiter(() => pollBlocked);
	// Submit acceptance runs on submitLimiter and must complete even while pollLimiter is saturated
	const accepted = await sim.submitLimiter(() => api.post("acceptOffer", "/accept", {}));
	assert.equal(acceptCompleted, true);
	assert.equal(accepted.body.assignment_id, "a-9");
	releasePoll();
	await hog;
});

test("shutdown clears staggered heartbeat timers cleanly without further requests", async () => {
	let heartbeats = 0;
	const api = {
		async get() { return { body: { offers: [] } }; },
		async post(op) {
			if (op === "heartbeat") {
				heartbeats++;
			}
			return { body: {} };
		}
	};
	const sim = new Simulation({
		api,
		config: {
			pollIntervalMs: 50,
			completeDeliveries: false,
			timeoutSeconds: 1,
			prepDelayMs: 0,
			locationIntervalMs: 40,
			staggerHeartbeats: true,
			seed: 1,
			ignoreOfferRatio: 0,
			offlineRiderRatio: 0
		},
		actors: {
			riders: [
				{ id: "r1", token: "t", capacity: 2 },
				{ id: "r2", token: "t", capacity: 2 }
			],
			restaurants: [],
			customers: []
		},
		metrics: { record() {}, failuresSummary() { return []; }, summary() { return {}; }, requestStats() { return {}; } }
	});
	sim.startStaggeredHeartbeats();
	assert.ok(sim.riderTimers.size > 0);
	await sim.stop();
	assert.equal(sim.riderTimers.size, 0);
	const countAfterStop = heartbeats;
	await new Promise(resolve => setTimeout(resolve, 90));
	assert.equal(heartbeats, countAfterStop);
});

test("heartbeat cadence and scheduling metrics are recorded accurately", async () => {
	let heartbeats = 0;
	const api = {
		async get() { return { body: { offers: [] } }; },
		async post(op) {
			if (op === "heartbeat") {
				heartbeats++;
			}
			return { body: {} };
		}
	};
	const sim = new Simulation({
		api,
		config: {
			pollIntervalMs: 50,
			completeDeliveries: false,
			timeoutSeconds: 1,
			prepDelayMs: 0,
			locationIntervalMs: 25,
			seed: 1,
			ignoreOfferRatio: 0,
			offlineRiderRatio: 0
		},
		actors: { riders: [{ id: "r1", token: "t", capacity: 2 }], restaurants: [], customers: [] },
		metrics: { record() {}, failuresSummary() { return []; }, summary() { return {}; }, requestStats() { return {}; } }
	});
	await sim.heartbeatOnce(Date.now());
	await new Promise(resolve => setTimeout(resolve, 30));
	await sim.heartbeatOnce(Date.now());
	const report = sim.report();

	assert.equal(heartbeats, 2);
	assert.equal(report.scheduling.missed_heartbeat_deadlines, 0);
	assert.equal(report.scheduling.overlapping_heartbeat_batches, 0);
	assert.equal(report.scheduling.heartbeat_interval_ms.count, 1);
	assert.ok(report.scheduling.heartbeat_interval_ms.p50 >= 20);
	assert.equal(report.scheduling.heartbeat_delay_ms.count, 2);
});

test("heartbeat timeline records scheduled, started, completed, and response timestamps", async () => {
	const api = {
		async get() { return { body: { offers: [] } }; },
		async post() { return { status: 204, body: {} }; }
	};
	const sim = simulation(api);
	sim.metrics = { failuresSummary() { return []; }, summary() { return {}; }, requestStats() { return {}; } };
	const dueAtMs = Date.now() - 100;

	await sim.heartbeatOnce(dueAtMs);

	const [event] = sim.report().scheduling.heartbeat_events;
	assert.equal(event.kind, "sent");
	assert.equal(event.outcome, 204);
	assert.equal(Date.parse(event.scheduled_at), dueAtMs);
	assert.ok(Date.parse(event.started_at) >= dueAtMs);
	assert.ok(Date.parse(event.completed_at) >= Date.parse(event.started_at));
	assert.equal(event.start_delay_ms, Date.parse(event.started_at) - dueAtMs);
});
