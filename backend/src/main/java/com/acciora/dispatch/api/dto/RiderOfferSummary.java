package com.acciora.dispatch.api.dto;

import java.time.Instant;
import java.util.UUID;

public record RiderOfferSummary(UUID offerId, UUID orderId, UUID restaurantId, String status,
		double distanceMeters, Instant createdAt, Instant expiresAt, Pickup pickup) {

	public record Pickup(double lat, double lng) {
	}

}
