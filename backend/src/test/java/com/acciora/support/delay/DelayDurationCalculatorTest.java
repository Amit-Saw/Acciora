package com.acciora.support.delay;

import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DelayDurationCalculatorTest {

	private final DelayDurationCalculator calculator =
			new DelayDurationCalculator(new DelayThresholdProperties(5, 5, 20, 2, 10, 5));

	@Test
	void shouldMeasureWholeMinutesBeyondReasonThreshold() {
		Instant now = Instant.parse("2026-12-22T12:00:00Z");
		var evidence = new DelayEvidence(OrderStatus.PICKED_UP, PaymentStatus.PAID,
				now.minusSeconds(3600), now.minusSeconds(3000), now.minusSeconds(2400),
				now.minusSeconds(1800), now.minusSeconds(2100), false, now.minusSeconds(120),
				"NO_ELIGIBLE_RIDER", 10, now);
		Map<DelayReason, Long> expected = Map.of(
				DelayReason.PAYMENT_PENDING, 55L,
				DelayReason.RESTAURANT_ACCEPTANCE_DELAY, 55L,
				DelayReason.RESTAURANT_PREPARATION_DELAY, 30L,
				DelayReason.DISPATCH_DELAY, 48L,
				DelayReason.NO_RIDER_AVAILABLE, 48L,
				DelayReason.PICKUP_DELAY, 25L,
				DelayReason.OFFER_TIMEOUT, 2L,
				DelayReason.DELIVERY_DELAY, 15L);
		expected.forEach((reason, minutes) -> assertEquals(minutes, calculator.minutes(evidence, reason), reason.name()));
		assertNull(calculator.minutes(evidence, DelayReason.RIDER_OFFLINE),
				"Offline duration cannot be inferred without last-seen evidence");
		assertNull(calculator.minutes(evidence, DelayReason.NONE));
		assertNull(calculator.minutes(evidence, DelayReason.INSUFFICIENT_DATA));
	}

	@Test
	void shouldNotInventMissingOrNegativeDurations() {
		Instant now = Instant.parse("2026-12-22T12:00:00Z");
		var missing = new DelayEvidence(OrderStatus.PLACED, PaymentStatus.PENDING, null,
				null, null, null, null, false, null, null, 10, now);
		assertNull(calculator.minutes(missing, DelayReason.PAYMENT_PENDING));
		assertNull(calculator.minutes(missing, DelayReason.PICKUP_DELAY));
		var future = new DelayEvidence(OrderStatus.PLACED, PaymentStatus.PENDING, now.plusSeconds(60),
				now, now, null, now.minusSeconds(60), false, null, null, 10, now);
		assertEquals(0L, calculator.minutes(future, DelayReason.PAYMENT_PENDING));
		assertEquals(0L, calculator.minutes(future, DelayReason.PICKUP_DELAY));
	}
}
