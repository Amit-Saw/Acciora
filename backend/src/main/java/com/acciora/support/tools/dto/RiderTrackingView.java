package com.acciora.support.tools.dto;

import java.time.Instant;
import java.util.UUID;

public record RiderTrackingView(UUID orderId, UUID riderId, Double lat, Double lng, Instant updatedAt,
		boolean online) {
}
