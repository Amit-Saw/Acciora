import test from "node:test";
import assert from "node:assert/strict";
import { ApiClient } from "../lib/api.js";

test("per-request timeout overrides the client default", async () => {
	const originalFetch = globalThis.fetch;
	globalThis.fetch = (_url, options) => new Promise((_resolve, reject) => {
		options.signal.addEventListener("abort", () => reject(options.signal.reason), { once: true });
	});
	const client = new ApiClient({ baseUrl: "https://example.test", metrics: { record() {} }, timeoutMs: 1000 });
	const keepAlive = setTimeout(() => {}, 100);
	const started = performance.now();
	try {
		await assert.rejects(client.get("test", "/", { timeoutMs: 5 }), { name: "TimeoutError" });
		assert.ok(performance.now() - started < 500, "the per-request timeout should fire before the default");
	} finally {
		clearTimeout(keepAlive);
		globalThis.fetch = originalFetch;
	}
});
