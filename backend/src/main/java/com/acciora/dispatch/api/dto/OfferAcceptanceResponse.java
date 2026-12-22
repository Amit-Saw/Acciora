package com.acciora.dispatch.api.dto;

import java.time.Instant;
import java.util.UUID;

public record OfferAcceptanceResponse(
		UUID offerId,
		UUID orderId,
		UUID riderId,
		UUID assignmentId,
		String status,
		String assignmentStatus,
		Instant assignedAt,
		int capacity,
		int activeAssignments,
		int availableCapacity) {
}
