package com.acciora.rider.location;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RiderLocationStore {

	/**
	 * Atomically stores the latest rider location and refreshes its freshness marker.
	 *
	 * @return the assigned increasing sequence, or 0 when the update was rejected
	 * because a newer client timestamp is already stored
	 */
	long update(UUID riderId, double latitude, double longitude, Instant clientTimestamp, Duration freshness);

	Optional<RiderLocation> find(UUID riderId);

	List<NearbyRider> findNearby(double latitude, double longitude, double radiusKm, int limit);

	void remove(UUID riderId);
}
