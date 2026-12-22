package com.acciora.support.delay;

import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DelayClassifierTest {

	private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");

	private final DelayClassifier classifier = new DelayClassifier(
			new DelayThresholdProperties(5, 5, 20, 2, 10, 5));

	@Test
	void shouldNotFlagYoungUnpaidOrder() {
		DelayResult result = classifier.classify(evidence(OrderStatus.PLACED, PaymentStatus.PENDING,
				NOW.minusSeconds(60), null, null, null, null, false, null, null));

		assertFalse(result.delayed());
		assertEquals(DelayReason.NONE, result.primaryReason());
	}

	@Test
	void shouldFlagPaymentPendingAfterThreshold() {
		DelayResult result = classifier.classify(evidence(OrderStatus.PLACED, PaymentStatus.PENDING,
				NOW.minusSeconds(6 * 60), null, null, null, null, false, null, null));

		assertTrue(result.delayed());
		assertEquals(DelayReason.PAYMENT_PENDING, result.primaryReason());
	}

	@Test
	void shouldFlagRestaurantAcceptanceDelay() {
		DelayResult result = classifier.classify(evidence(OrderStatus.PLACED, PaymentStatus.PAID,
				NOW.minusSeconds(6 * 60), null, null, null, null, false, null, null));

		assertEquals(DelayReason.RESTAURANT_ACCEPTANCE_DELAY, result.primaryReason());
	}

	@Test
	void shouldNotFlagAcceptanceWithinWindow() {
		DelayResult result = classifier.classify(evidence(OrderStatus.PLACED, PaymentStatus.PAID,
				NOW.minusSeconds(2 * 60), null, null, null, null, false, null, null));

		assertEquals(DelayReason.NONE, result.primaryReason());
	}

	@Test
	void shouldFlagPreparationDelay() {
		DelayResult result = classifier.classify(evidence(OrderStatus.ACCEPTED, PaymentStatus.PAID,
				NOW.minusSeconds(60 * 60), NOW.minusSeconds(25 * 60), null, null, null, false, null, null));

		assertEquals(DelayReason.RESTAURANT_PREPARATION_DELAY, result.primaryReason());
	}

	@Test
	void shouldFlagOfferTimeoutBeforeDispatchDelay() {
		DelayResult result = classifier.classify(evidence(OrderStatus.ACCEPTED, PaymentStatus.PAID,
				NOW.minusSeconds(60 * 60), NOW.minusSeconds(10 * 60), null, null, null, false,
				NOW.minusSeconds(30), null));

		assertEquals(DelayReason.OFFER_TIMEOUT, result.primaryReason());
		assertTrue(result.supportingReasons().contains(DelayReason.DISPATCH_DELAY));
	}

	@Test
	void shouldFlagNoRiderAvailableWithDispatchDelayAsSupporting() {
		DelayResult result = classifier.classify(evidence(OrderStatus.ACCEPTED, PaymentStatus.PAID,
				NOW.minusSeconds(60 * 60), NOW.minusSeconds(5 * 60), null, null, null, false, null,
				"NO_ELIGIBLE_RIDER"));

		assertEquals(DelayReason.NO_RIDER_AVAILABLE, result.primaryReason());
		assertTrue(result.supportingReasons().contains(DelayReason.DISPATCH_DELAY));
	}

	@Test
	void shouldFlagDispatchDelayWhenAssignmentIsSlow() {
		DelayResult result = classifier.classify(evidence(OrderStatus.ACCEPTED, PaymentStatus.PAID,
				NOW.minusSeconds(60 * 60), NOW.minusSeconds(3 * 60), null, null, null, false, null, null));

		assertEquals(DelayReason.DISPATCH_DELAY, result.primaryReason());
	}

	@Test
	void shouldFlagRiderOffline() {
		DelayResult result = classifier.classify(evidence(OrderStatus.ACCEPTED, PaymentStatus.PAID,
				NOW.minusSeconds(60 * 60), NOW.minusSeconds(60), null, null, NOW.minusSeconds(30), false, null,
				null));

		assertEquals(DelayReason.RIDER_OFFLINE, result.primaryReason());
	}

	@Test
	void shouldFlagPickupDelayAfterReadyAndAssigned() {
		DelayResult result = classifier.classify(evidence(OrderStatus.READY, PaymentStatus.PAID,
				NOW.minusSeconds(60 * 60), NOW.minusSeconds(40 * 60), NOW.minusSeconds(15 * 60), null,
				NOW.minusSeconds(14 * 60), true, null, null));

		assertEquals(DelayReason.PICKUP_DELAY, result.primaryReason());
	}

	@Test
	void shouldFlagDeliveryDelayBeyondGrace() {
		DelayResult result = classifier.classify(evidence(OrderStatus.PICKED_UP, PaymentStatus.PAID,
				NOW.minusSeconds(60 * 60), NOW.minusSeconds(50 * 60), NOW.minusSeconds(45 * 60),
				NOW.minusSeconds(30 * 60), NOW.minusSeconds(30 * 60), true, null, null));

		assertEquals(DelayReason.DELIVERY_DELAY, result.primaryReason());
	}

	@Test
	void shouldReportNoDelayForTerminalOrders() {
		for (OrderStatus terminal : new OrderStatus[] {OrderStatus.DELIVERED, OrderStatus.CANCELLED}) {
			DelayResult result = classifier.classify(evidence(terminal, PaymentStatus.PAID,
					NOW.minusSeconds(60 * 60), NOW.minusSeconds(50 * 60), null, null, null, false, null, null));
			assertFalse(result.delayed());
			assertEquals(DelayReason.NONE, result.primaryReason());
		}
	}

	@Test
	void shouldReportInsufficientDataInsteadOfFabricatingCauses() {
		DelayResult inconsistent = classifier.classify(evidence(OrderStatus.ACCEPTED, PaymentStatus.PAID,
				NOW.minusSeconds(60 * 60), null, null, null, null, false, null, null));
		assertEquals(DelayReason.INSUFFICIENT_DATA, inconsistent.primaryReason());
		assertFalse(inconsistent.delayed());

		DelayResult unknown = classifier.classify(new DelayEvidence(null, null, null, null, null, null, null,
				false, null, null, 10, NOW));
		assertEquals(DelayReason.INSUFFICIENT_DATA, unknown.primaryReason());
	}

	@Test
	void shouldNotFlagPickupWithoutReadyOrAssignmentTimestamps() {
		DelayResult result = classifier.classify(evidence(OrderStatus.ACCEPTED, PaymentStatus.PAID,
				NOW.minusSeconds(60 * 60), NOW.minusSeconds(30 * 60), null, null, NOW.minusSeconds(30), true, null,
				null));

		assertFalse(result.primaryReason() == DelayReason.PICKUP_DELAY);
	}

	@Test
	void shouldHandleMissingCreatedAtWithoutInventingDelay() {
		DelayResult result = classifier.classify(evidence(OrderStatus.PLACED, PaymentStatus.PAID, null, null,
				null, null, null, false, null, null));

		assertEquals(DelayReason.NONE, result.primaryReason());
	}

	@Test
	void shouldBeDeterministicForIdenticalEvidence() {
		DelayEvidence evidence = evidence(OrderStatus.ACCEPTED, PaymentStatus.PAID, NOW.minusSeconds(60 * 60),
				NOW.minusSeconds(25 * 60), null, null, NOW.minusSeconds(20 * 60), false, null, null);

		assertEquals(classifier.classify(evidence), classifier.classify(evidence));
	}

	private DelayEvidence evidence(OrderStatus status, PaymentStatus payment, Instant createdAt,
			Instant acceptedAt, Instant readyAt, Instant pickedUpAt, Instant assignedAt, boolean riderOnline,
			Instant offerExpiry, String failureReason) {
		return new DelayEvidence(status, payment, createdAt, acceptedAt, readyAt, pickedUpAt, assignedAt,
				riderOnline, offerExpiry, failureReason, 10, NOW);
	}
}
