import test from "node:test";
import assert from "node:assert/strict";
import { provisionActors } from "../lib/actors.js";

test("actor provisioning uses its own timeout without retrying", async () => {
	let calls = 0;
	const api = {
		async post(operation, path, options) {
			calls++;
			assert.equal(operation, "generateActors");
			assert.equal(path, "/api/eval/actors");
			assert.equal(options.timeoutMs, 60000);
			return { body: { riders: [], restaurants: [], customers: [] } };
		}
	};
	await provisionActors(api, {
		riders: 0, restaurants: 0, customers: 0, riderCapacity: 2,
		nearLat: 21, nearLng: 79, actorRequestTimeoutMs: 60000
	});
	assert.equal(calls, 1);
});

test("actor provisioning does not retry a timed-out non-idempotent request", async () => {
	let calls = 0;
	const api = {
		async post() {
			calls++;
			throw new DOMException("Timed out", "TimeoutError");
		}
	};
	await assert.rejects(provisionActors(api, {
		riders: 1, restaurants: 1, customers: 1, riderCapacity: 2,
		nearLat: 21, nearLng: 79, actorRequestTimeoutMs: 60000
	}), { name: "TimeoutError" });
	assert.equal(calls, 1);
});
