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

	/**
	 * Atomically stores the latest rider location and returns the committed location
	 * metadata without issuing a follow-up read, or empty when rejected as stale.
	 */
	default Optional<RiderLocation> updateAndReturn(UUID riderId, double latitude, double longitude,
			Instant clientTimestamp, Duration freshness) {
		long sequence = update(riderId, latitude, longitude, clientTimestamp, freshness);
		return sequence == 0 ? Optional.empty() : find(riderId);
	}

	Optional<RiderLocation> find(UUID riderId);

	List<NearbyRider> findNearby(double latitude, double longitude, double radiusKm, int limit);

	/**
	 * Removes GEO and last-seen entries whose stored update is older than the
	 * cutoff, rechecking the latest update so a newly refreshed rider is kept.
	 *
	 * @return rider ids that were removed
	 */
	List<UUID> cleanup(Instant cutoff, int batchSize);

	void remove(UUID riderId);
}
