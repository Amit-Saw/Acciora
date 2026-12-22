package com.acciora.rider.api.dto;

import java.time.Instant;
import java.util.UUID;

public record RiderProfileResponse(
		UUID id,
		String displayName,
		int capacity,
		int activeAssignments,
		int availableCapacity,
		boolean available,
		boolean online,
		Instant lastSeenAt) {
}
