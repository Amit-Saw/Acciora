import { createHmac } from "node:crypto";

/**
 * Signs exactly the bytes that will be sent. The backend verifies
 * HMAC-SHA256(`${timestamp}.${body}`) and returns `t=<ts>,v1=<hex>`.
 */
export function sign(body, timestampSeconds, secret) {
	const digest = createHmac("sha256", secret)
		.update(`${timestampSeconds}.${body}`, "utf8")
		.digest("hex");
	return `t=${timestampSeconds},v1=${digest}`;
}

export function paymentPayload({ eventId, orderId, amount, currency = null }) {
	return JSON.stringify({
		id: eventId,
		type: "payment.succeeded",
		data: currency === null
			? { order_id: orderId, amount }
			: { order_id: orderId, amount, currency }
	});
}

export function signedPayment(event, secret, nowSeconds = Math.floor(Date.now() / 1000)) {
	const body = paymentPayload(event);
	return { body, signature: sign(body, nowSeconds, secret) };
}
