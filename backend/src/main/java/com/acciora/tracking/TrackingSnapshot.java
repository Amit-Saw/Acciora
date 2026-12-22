package com.acciora.tracking;

import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;

import java.time.Instant;
import java.util.UUID;

public record TrackingSnapshot(
		UUID orderId,
		OrderStatus status,
		PaymentStatus paymentStatus,
		UUID riderId,
		RiderPosition riderLocation,
		Integer etaMinutes,
		Instant estimatedArrivalAt,
		String etaAvailability,
		long orderVersion,
		Instant timestamp) {

	public record RiderPosition(double lat, double lng, Instant updatedAt, boolean online, long sequence) {
	}

	public boolean isTerminal() {
		return status == OrderStatus.DELIVERED || status == OrderStatus.CANCELLED;
	}
}
