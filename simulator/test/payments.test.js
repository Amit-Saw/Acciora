import test from "node:test";
import assert from "node:assert/strict";
import { sign, paymentPayload, signedPayment } from "../lib/payments.js";

test("payment payload uses the evaluator-compatible snake_case structure", () => {
	const body = JSON.parse(paymentPayload({ eventId: "event-1", orderId: "order-1", amount: 450 }));
	assert.deepEqual(body, {
		id: "event-1",
		type: "payment.succeeded",
		data: { order_id: "order-1", amount: 450 }
	});
	assert.deepEqual(JSON.parse(paymentPayload({
		eventId: "e", orderId: "o", amount: 1, currency: "INR"
	})).data, { order_id: "o", amount: 1, currency: "INR" });
});

test("signature covers the timestamp and the exact body bytes", () => {
	// Stable vector: changing either the timestamp or body must change the digest.
	const body = "{\"a\":1}";
	const signature = sign(body, 1700000000, "secret");
	assert.match(signature, /^t=1700000000,v1=[0-9a-f]{64}$/);
	assert.notEqual(signature, sign(body, 1700000001, "secret"));
	assert.notEqual(signature, sign("{\"a\":2}", 1700000000, "secret"));
	assert.notEqual(signature, sign(body, 1700000000, "other-secret"));
	assert.equal(signature, sign(body, 1700000000, "secret"));
});

test("signed payment keeps body and signature consistent", () => {
	const { body, signature } = signedPayment({ eventId: "e", orderId: "o", amount: 10 }, "secret", 1700000000);
	assert.equal(signature, sign(body, 1700000000, "secret"));
});
