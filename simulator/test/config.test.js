import test from "node:test";
import assert from "node:assert/strict";
import { loadConfig } from "../lib/config.js";
import { limiter } from "../lib/util.js";

const secret = ["--webhook-secret", "test-secret"];

test("mandatory preset exercises 200 orders and 100 riders", () => {
	const config = loadConfig(["--scenario", "mandatory", ...secret]);
	assert.equal(config.orders, 200);
	assert.equal(config.riders, 100);
	assert.equal(config.riderCapacity, 2);
	assert.equal(config.locationIntervalMs, 5000);
	assert.equal(config.pollIntervalMs, 1000);
	assert.equal(config.staggerHeartbeats, false);
});

test("explicit options override the scenario preset", () => {
	const config = loadConfig(["--scenario", "smoke", "--orders", "7", "--near-lat", "10.5", ...secret]);
	assert.equal(config.orders, 7);
	assert.equal(config.riders, 2);
	assert.equal(config.nearLat, 10.5);
});

test("request timeout is configurable for slow hosting", () => {
	assert.equal(loadConfig(["--scenario", "smoke", ...secret]).requestTimeoutMs, 20000);
	assert.equal(loadConfig(["--scenario", "smoke", "--request-timeout-ms", "90000", ...secret])
		.requestTimeoutMs, 90000);
});

test("actor provisioning timeout is independently configurable and defaults to the request timeout", () => {
	assert.equal(loadConfig(["--scenario", "smoke", ...secret]).actorRequestTimeoutMs, 20000);
	assert.equal(loadConfig(["--scenario", "smoke", "--request-timeout-ms", "90000", ...secret])
		.actorRequestTimeoutMs, 90000);
	const config = loadConfig(["--scenario", "smoke", "--actor-request-timeout-ms", "60000", ...secret]);
	assert.equal(config.actorRequestTimeoutMs, 60000);
	assert.equal(config.requestTimeoutMs, 20000);
	assert.throws(() => loadConfig(["--scenario", "smoke", "--actor-request-timeout-ms", "0", ...secret]),
		/positive/);
});

test("invalid configuration is rejected before any request", () => {
	assert.throws(() => loadConfig(["--scenario", "smoke", "--request-timeout-ms", "0", ...secret]),
		/positive/);
	assert.throws(() => loadConfig(["--scenario", "smoke", "--orders", "-1", ...secret]), /non-negative/);
	assert.throws(() => loadConfig(["--scenario", "smoke", "--rider-capacity", "0", ...secret]), /positive/);
	assert.throws(() => loadConfig(["--scenario", "smoke"]), /PAYMENT_WEBHOOK_SECRET/);
	assert.throws(() => loadConfig(["--scenario", "smoke", "--base-url", "https://example.com", ...secret]),
		/allow-remote/);
	assert.throws(() => loadConfig(["--scenario", "smoke", "--unknown", "1", ...secret]), /Unknown option/);
});

test("limiter bounds concurrent operations", async () => {
	let active = 0;
	let maximum = 0;
	const limited = limiter(2);
	await Promise.all([1, 2, 3, 4, 5].map(() => limited(async () => {
		active++;
		maximum = Math.max(maximum, active);
		await new Promise(resolve => setTimeout(resolve, 5));
		active--;
	})));
	assert.equal(maximum, 2);
});
