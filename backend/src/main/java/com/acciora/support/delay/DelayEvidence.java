package com.acciora.support.delay;

import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;

import java.time.Instant;

/**
 * All evidence required for deterministic delay classification. Nullable fields
 * represent information that may genuinely be unknown.
 */
public record DelayEvidence(
		OrderStatus status,
		PaymentStatus paymentStatus,
		Instant createdAt,
		Instant acceptedAt,
		Instant readyAt,
		Instant pickedUpAt,
		Instant assignedAt,
		boolean riderOnline,
		Instant pendingOfferExpiresAt,
		String lastDispatchFailureReason,
		double expectedDeliveryMinutes,
		Instant evaluatedAt) {
}
