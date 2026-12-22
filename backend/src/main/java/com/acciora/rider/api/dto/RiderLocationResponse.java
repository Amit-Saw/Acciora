package com.acciora.rider.api.dto;

import java.time.Instant;
import java.util.UUID;

public record RiderLocationResponse(UUID riderId, double lat, double lng, boolean online, Instant updatedAt) {
}
