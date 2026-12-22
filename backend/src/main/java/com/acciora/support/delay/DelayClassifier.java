package com.acciora.support.delay;

import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic delay classification. Reasons are evaluated in a fixed
 * precedence order; identical evidence always produces identical results and
 * missing evidence never yields a fabricated cause.
 */
@Component
public class DelayClassifier {

	private final DelayThresholdProperties thresholds;

	public DelayClassifier(DelayThresholdProperties thresholds) {
		this.thresholds = thresholds;
	}

	public DelayResult classify(DelayEvidence evidence) {
		Instant now = evidence.evaluatedAt();
		if (now == null || evidence.status() == null || evidence.paymentStatus() == null) {
			return insufficient(now);
		}
		if (evidence.status() == OrderStatus.DELIVERED || evidence.status() == OrderStatus.CANCELLED) {
			return result(now, List.of());
		}
		if (evidence.status() != OrderStatus.PLACED && evidence.acceptedAt() == null) {
			return insufficient(now);
		}

		List<DelayReason> reasons = new ArrayList<>();

		if (evidence.paymentStatus() != PaymentStatus.PAID) {
			if (elapsedMinutes(evidence.createdAt(), now) >= thresholds.paymentPendingMinutes()) {
				reasons.add(DelayReason.PAYMENT_PENDING);
			}
			return result(now, reasons);
		}

		if (evidence.acceptedAt() == null && elapsedMinutes(evidence.createdAt(), now) >= thresholds
				.acceptanceMinutes()) {
			reasons.add(DelayReason.RESTAURANT_ACCEPTANCE_DELAY);
			return result(now, reasons);
		}
		if (evidence.acceptedAt() != null) {
			if (evidence.readyAt() == null
					&& elapsedMinutes(evidence.acceptedAt(), now) >= thresholds.preparationMinutes()) {
				reasons.add(DelayReason.RESTAURANT_PREPARATION_DELAY);
			}
			if (evidence.assignedAt() == null) {
				if (isPast(evidence.pendingOfferExpiresAt(), now)) {
					reasons.add(DelayReason.OFFER_TIMEOUT);
				}
				if ("NO_ELIGIBLE_RIDER".equals(evidence.lastDispatchFailureReason())) {
					reasons.add(DelayReason.NO_RIDER_AVAILABLE);
				}
				if (elapsedMinutes(evidence.acceptedAt(), now) >= thresholds.assignmentMinutes()) {
					reasons.add(DelayReason.DISPATCH_DELAY);
				}
			}
			else {
				if (!evidence.riderOnline()) {
					reasons.add(DelayReason.RIDER_OFFLINE);
				}
				if (evidence.readyAt() != null && evidence.pickedUpAt() == null
						&& elapsedMinutes(later(evidence.readyAt(), evidence.assignedAt()),
								now) >= thresholds.pickupMinutes()) {
					reasons.add(DelayReason.PICKUP_DELAY);
				}
				if (evidence.pickedUpAt() != null && elapsedMinutes(evidence.pickedUpAt(),
						now) > evidence.expectedDeliveryMinutes() + thresholds.deliveryGraceMinutes()) {
					reasons.add(DelayReason.DELIVERY_DELAY);
				}
			}
		}

		return result(now, reasons);
	}

	private DelayResult result(Instant now, List<DelayReason> reasons) {
		if (reasons.isEmpty()) {
			return new DelayResult(false, DelayReason.NONE, List.of(), now);
		}
		return new DelayResult(true, reasons.getFirst(), reasons.subList(1, reasons.size()), now);
	}

	private DelayResult insufficient(Instant now) {
		return new DelayResult(false, DelayReason.INSUFFICIENT_DATA, List.of(), now);
	}

	private static long elapsedMinutes(Instant since, Instant now) {
		return (since == null) ? 0 : Duration.between(since, now).toMinutes();
	}

	private static boolean isPast(Instant instant, Instant now) {
		return instant != null && instant.isBefore(now);
	}

	private static Instant later(Instant first, Instant second) {
		if (first == null) {
			return second;
		}
		if (second == null) {
			return first;
		}
		return first.isAfter(second) ? first : second;
	}
}
