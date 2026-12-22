package com.acciora.support.delay;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/** Whole overdue minutes using the classifier's configured thresholds. */
@Component
public class DelayDurationCalculator {

	private final DelayThresholdProperties thresholds;

	public DelayDurationCalculator(DelayThresholdProperties thresholds) {
		this.thresholds = thresholds;
	}

	public Long minutes(DelayEvidence evidence, DelayReason reason) {
		return switch (reason) {
			case PAYMENT_PENDING -> overdue(evidence.createdAt(), evidence, thresholds.paymentPendingMinutes());
			case RESTAURANT_ACCEPTANCE_DELAY -> overdue(evidence.createdAt(), evidence, thresholds.acceptanceMinutes());
			case RESTAURANT_PREPARATION_DELAY -> overdue(evidence.acceptedAt(), evidence, thresholds.preparationMinutes());
			case NO_RIDER_AVAILABLE, DISPATCH_DELAY -> overdue(evidence.acceptedAt(), evidence, thresholds.assignmentMinutes());
			case OFFER_TIMEOUT -> overdue(evidence.pendingOfferExpiresAt(), evidence, 0);
			case PICKUP_DELAY -> overdue(later(evidence.readyAt(), evidence.assignedAt()), evidence, thresholds.pickupMinutes());
			case DELIVERY_DELAY -> overdue(evidence.pickedUpAt(), evidence,
					evidence.expectedDeliveryMinutes() + thresholds.deliveryGraceMinutes());
			// The classifier only retains an online flag, not the last-seen timestamp.
			// Do not fabricate an offline duration or a duration for non-delay states.
			case RIDER_OFFLINE, NONE, INSUFFICIENT_DATA -> null;
		};
	}

	private Long overdue(Instant since, DelayEvidence evidence, double threshold) {
		if (since == null || evidence.evaluatedAt() == null) {
			return null;
		}
		double minutes = Duration.between(since, evidence.evaluatedAt()).toMillis() / 60000.0;
		return Math.max(0L, (long) Math.floor(minutes - threshold));
	}

	private Instant later(Instant first, Instant second) {
		if (first == null || second == null) {
			return null;
		}
		return first.isAfter(second) ? first : second;
	}
}
