package com.acciora.rider.application;

import com.acciora.infrastructure.messaging.TrackingEventPublisher;
import com.acciora.rider.location.RiderLocationProperties;
import com.acciora.rider.location.RiderLocationStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.UUID;

@Component
public class RiderLocationCleanupJob {

	private static final Logger log = LoggerFactory.getLogger(RiderLocationCleanupJob.class);

	private static final int BATCH_SIZE = 500;

	private final RiderLocationStore locations;

	private final RiderLocationProperties properties;

	private final TrackingEventPublisher trackingEvents;

	private final Clock clock;

	public RiderLocationCleanupJob(RiderLocationStore locations, RiderLocationProperties properties,
			TrackingEventPublisher trackingEvents, Clock clock) {
		this.locations = locations;
		this.properties = properties;
		this.trackingEvents = trackingEvents;
		this.clock = clock;
	}

	@Scheduled(fixedDelayString = "${acciora.rider-location.cleanup-interval-ms:30000}")
	public void cleanStaleLocations() {
		UUID[] removed = locations
				.cleanup(clock.instant().minusSeconds(properties.offlineThresholdSeconds()), BATCH_SIZE)
				.toArray(UUID[]::new);
		for (UUID riderId : removed) {
			trackingEvents.riderOffline(riderId);
		}
		if (removed.length > 0) {
			log.debug("Removed {} stale rider GEO members", removed.length);
		}
	}
}
