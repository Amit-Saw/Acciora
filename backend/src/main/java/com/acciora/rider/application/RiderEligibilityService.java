package com.acciora.rider.application;

import com.acciora.rider.location.NearbyRider;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RiderEligibilityService {

	private final RiderLocationStore locations;

	private final RiderRepository riders;

	public RiderEligibilityService(RiderLocationStore locations, RiderRepository riders) {
		this.locations = locations;
		this.riders = riders;
	}

	/**
	 * Returns rider identifiers eligible for a new delivery offer, nearest first.
	 * Freshness comes from Redis; availability, enablement and capacity come from
	 * authoritative database state, retrieved in one bounded batch query.
	 */
	@Transactional(readOnly = true)
	public List<UUID> eligibleRiderIds(double latitude, double longitude, double radiusKm, int limit) {
		List<NearbyRider> nearby = locations.findNearby(latitude, longitude, radiusKm, limit);
		if (nearby.isEmpty()) {
			return List.of();
		}
		Map<UUID, Rider> byId = riders.findAllById(nearby.stream().map(NearbyRider::riderId).toList()).stream()
				.collect(Collectors.toMap(Rider::getId, Function.identity()));

		return nearby.stream()
				.map(candidate -> byId.get(candidate.riderId()))
				.filter(Objects::nonNull)
				.filter(rider -> rider.isEnabled())
				.filter(rider -> rider.isAvailable())
				.filter(rider -> rider.getActiveAssignments() < rider.getCapacity())
				.map(Rider::getId)
				.toList();
	}
}
