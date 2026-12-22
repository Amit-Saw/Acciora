package com.acciora.rider.location;

import java.time.Instant;
import java.util.UUID;

public record RiderLocation(UUID riderId, double latitude, double longitude, Instant updatedAt, long sequence) {
}
