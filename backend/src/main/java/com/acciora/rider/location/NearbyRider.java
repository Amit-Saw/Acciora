package com.acciora.rider.location;

import java.util.UUID;

public record NearbyRider(UUID riderId, double distanceMeters) {
}
