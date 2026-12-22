package com.acciora.support.tools.dto;

import java.time.Instant;
import java.util.UUID;

public record DispatchStatusView(UUID orderId, String jobStatus, int attempts, Instant nextAttemptAt,
		String lastFailureReason, UUID pendingOfferId, Instant pendingOfferExpiresAt, UUID activeAssignmentId,
		UUID assignedRiderId, Instant assignedAt) {
}
