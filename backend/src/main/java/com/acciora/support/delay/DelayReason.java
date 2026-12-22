package com.acciora.support.delay;

/** External delay reason values as defined by the API contract. */
public enum DelayReason {
	NONE,
	PAYMENT_PENDING,
	RESTAURANT_ACCEPTANCE_DELAY,
	RESTAURANT_PREPARATION_DELAY,
	NO_RIDER_AVAILABLE,
	DISPATCH_DELAY,
	OFFER_TIMEOUT,
	PICKUP_DELAY,
	RIDER_OFFLINE,
	DELIVERY_DELAY,
	INSUFFICIENT_DATA
}
