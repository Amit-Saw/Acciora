package com.acciora.rider.application;

import com.acciora.auth.domain.Role;
import com.acciora.rider.api.dto.RiderLocationRequest;
import com.acciora.rider.api.dto.RiderLocationResponse;
import com.acciora.rider.api.dto.RiderProfileResponse;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.location.RiderLocation;
import com.acciora.rider.location.RiderLocationProperties;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.shared.error.BusinessConflictException;
import com.acciora.shared.error.ForbiddenOperationException;
import com.acciora.shared.error.ResourceNotFoundException;
import com.acciora.infrastructure.messaging.TrackingEventPublisher;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class RiderService {

	private final RiderRepository riders;

	private final RiderLocationStore locations;

	private final RiderLocationProperties properties;

	private final Clock clock;

	private final TrackingEventPublisher trackingEvents;

	public RiderService(RiderRepository riders, RiderLocationStore locations, RiderLocationProperties properties,
			Clock clock, TrackingEventPublisher trackingEvents) {
		this.riders = riders;
		this.locations = locations;
		this.properties = properties;
		this.clock = clock;
		this.trackingEvents = trackingEvents;
	}

	@Transactional(readOnly = true)
	public RiderLocationResponse updateLocation(Jwt jwt, UUID riderId, RiderLocationRequest request) {
		Rider rider = requireOwnedRider(jwt, riderId);
		long sequence = locations.update(rider.getId(), request.lat(), request.lng(), request.timestamp(),
				Duration.ofSeconds(properties.offlineThresholdSeconds()));
		if (sequence == 0) {
			throw new BusinessConflictException("STALE_LOCATION",
					"A newer location update is already stored for this rider.");
		}
		// Publish only after the authoritative location write succeeded.
		locations.find(rider.getId()).ifPresent(trackingEvents::riderLocation);
		// Dispatch is never triggered from this request; location writing stays bounded.
		return new RiderLocationResponse(rider.getId(), request.lat(), request.lng(), true, clock.instant());
	}

	@Transactional(readOnly = true)
	public RiderProfileResponse profile(Jwt jwt, UUID riderId) {
		Role role = Role.valueOf(jwt.getClaimAsString("role"));
		Rider rider = (role == Role.ADMIN) ? riders.findById(riderId).orElseThrow(this::notFound)
				: requireOwnedRider(jwt, riderId);
		return toProfile(rider);
	}

	@Transactional
	public RiderProfileResponse updateAvailability(Jwt jwt, UUID riderId, boolean available) {
		Rider rider = requireOwnedRider(jwt, riderId);
		rider.updateAvailability(available);
		return toProfile(rider);
	}

	private RiderProfileResponse toProfile(Rider rider) {
		RiderLocation location = locations.find(rider.getId()).orElse(null);
		Instant lastSeen = (location == null) ? null : location.updatedAt();
		boolean online = lastSeen != null
				&& Duration.between(lastSeen, clock.instant()).getSeconds() < properties.offlineThresholdSeconds();

		return new RiderProfileResponse(rider.getId(), rider.getDisplayName(), rider.getCapacity(),
				rider.getActiveAssignments(), rider.getCapacity() - rider.getActiveAssignments(),
				rider.isAvailable(), online, lastSeen);
	}

	private Rider requireOwnedRider(Jwt jwt, UUID riderId) {
		UUID userId = UUID.fromString(jwt.getSubject());
		Rider rider = riders.findById(riderId).orElseThrow(this::notFound);
		if (!rider.getUser().getId().equals(userId)) {
			throw notFound();
		}
		return rider;
	}

	private ResourceNotFoundException notFound() {
		return new ResourceNotFoundException("RIDER_NOT_FOUND", "The requested rider does not exist.");
	}
}
