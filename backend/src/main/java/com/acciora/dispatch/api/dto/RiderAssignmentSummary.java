package com.acciora.dispatch.api.dto;

import java.time.Instant;
import java.util.UUID;

public record RiderAssignmentSummary(
		UUID id,
		UUID orderId,
		String status,
		String orderStatus,
		Instant assignedAt,
		Instant endedAt,
		Pickup pickup,
		Delivery delivery) {

	public record Pickup(double lat, double lng) {
	}

	public record Delivery(double lat, double lng) {
	}
}
