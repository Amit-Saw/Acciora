/** Records per-operation latencies and honest failure counts. */
export class Metrics {

	#latencies = new Map();

	failures = new Map();

	record(operation, milliseconds, outcome = 200) {
		const values = this.#latencies.get(operation) ?? [];
		values.push(milliseconds);
		this.#latencies.set(operation, values);
		if (outcome !== 200 && outcome !== 201) {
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
