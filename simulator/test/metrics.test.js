import test from "node:test";
import assert from "node:assert/strict";
import { latencySummary, Metrics, percentile } from "../lib/metrics.js";

test("percentiles use nearest-rank over sorted values", () => {
	const sorted = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10];
	assert.equal(percentile(sorted, 0.5), 5);
	assert.equal(percentile(sorted, 0.95), 10);
	assert.equal(percentile([], 0.99), 0);
	assert.deepEqual(latencySummary([30, 10, 20]), { count: 3, p50: 20, p95: 30, p99: 30, max: 30 });
});

test("metrics count failures by operation and status without hiding any", () => {
	const metrics = new Metrics();
	metrics.record("createOrder", 5, 201);
	metrics.record("acceptOffer", 7, 409);
	metrics.record("acceptOffer", 9, 409);
	metrics.record("heartbeat", 2, "network");
	assert.equal(metrics.failureCount(), 3);
	assert.deepEqual(metrics.failuresSummary(), [
		{ operation: "acceptOffer", status: "409", count: 2 },
		{ operation: "heartbeat", status: "network", count: 1 }
	]);
	assert.equal(metrics.summary().createOrder.count, 1);
});
