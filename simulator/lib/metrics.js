/** Records per-operation latencies and honest failure counts. */
export class Metrics {

	#latencies = new Map();

	#observations = [];

	failures = new Map();

	record(operation, milliseconds, outcome = 200) {
		const values = this.#latencies.get(operation) ?? [];
		values.push(milliseconds);
		this.#latencies.set(operation, values);
		this.#observations.push({
			operation,
			duration_ms: Math.round(milliseconds * 100) / 100,
			outcome: String(outcome),
			timestamp_ms: Date.now()
		});
		if (!isSuccessful(outcome)) {
			const key = `${operation}:${outcome}`;
			this.failures.set(key, (this.failures.get(key) ?? 0) + 1);
		}
	}

	failureCount() {
		return [...this.failures.values()].reduce((total, value) => total + value, 0);
	}

	summary() {
		const result = {};
		for (const [operation, values] of [...this.#latencies.entries()].sort()) {
			result[operation] = latencySummary(values);
		}
		return result;
	}

	failuresSummary() {
		return [...this.failures.entries()].sort()
			.map(([key, count]) => {
				const [operation, status] = key.split(":");
				return { operation, status, count };
			});
	}

	requestStats(durationSeconds = null) {
		const endpoints = new Map();
		const statuses = new Map();
		const seconds = new Map();
		for (const observation of this.#observations) {
			const success = isSuccessful(observation.outcome);
			const endpoint = endpoints.get(observation.operation) ?? { all: [], successful: [], failed: [] };
			endpoint.all.push(observation.duration_ms);
			endpoint[success ? "successful" : "failed"].push(observation.duration_ms);
			endpoints.set(observation.operation, endpoint);
			statuses.set(observation.outcome, (statuses.get(observation.outcome) ?? 0) + 1);
			const second = Math.floor(observation.timestamp_ms / 1000);
			seconds.set(second, (seconds.get(second) ?? 0) + 1);
		}
		return {
			total: this.#observations.length,
			successful: this.#observations.filter(item => isSuccessful(item.outcome)).length,
			failed: this.#observations.filter(item => !isSuccessful(item.outcome)).length,
			status_distribution: Object.fromEntries([...statuses.entries()].sort()),
			average_rps: durationSeconds > 0 ? round(this.#observations.length / durationSeconds) : null,
			peak_rps_1s: Math.max(0, ...seconds.values()),
			endpoints: Object.fromEntries([...endpoints.entries()].sort().map(([operation, values]) => [operation, {
				requests: values.all.length,
				successful: values.successful.length,
				failed: values.failed.length,
				latency_ms: {
					all: latencySummary(values.all),
					successful: latencySummary(values.successful),
					failed: latencySummary(values.failed)
				}
			}])),
			observations: this.#observations
		};
	}
}

function isSuccessful(outcome) {
	return /^2\d\d$/.test(String(outcome));
}

export function latencySummary(values) {
	const sorted = [...values].sort((left, right) => left - right);
	return {
		count: sorted.length,
		p50: round(percentile(sorted, 0.5)),
		p95: round(percentile(sorted, 0.95)),
		p99: round(percentile(sorted, 0.99)),
		max: round(sorted.at(-1) ?? 0)
	};
}

export function percentile(sortedValues, fraction) {
	if (sortedValues.length === 0) {
		return 0;
	}
	const index = Math.min(sortedValues.length - 1, Math.ceil(fraction * sortedValues.length) - 1);
	return sortedValues[Math.max(0, index)];
}

function round(value) {
	return Math.round(value * 100) / 100;
}
