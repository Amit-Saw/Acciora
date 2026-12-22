package com.acciora.infrastructure.messaging;

import com.acciora.rider.location.RiderLocation;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Publishes ephemeral tracking notifications to Redis Pub/Sub. Durable order
 * events travel through the transactional outbox; only already-committed or
 * authoritative ephemeral state (accepted rider location) is published here.
 */
@Component
public class TrackingEventPublisher {

	private final StringRedisTemplate redis;

	private final OutboxProperties properties;

	private final ObjectMapper mapper;

	private final Clock clock;

	public TrackingEventPublisher(StringRedisTemplate redis, OutboxProperties properties, ObjectMapper mapper,
			Clock clock) {
		this.redis = redis;
		this.properties = properties;
		this.mapper = mapper;
		this.clock = clock;
	}

	public void riderLocation(RiderLocation location) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("lat", location.latitude());
		payload.put("lng", location.longitude());
		payload.put("sequence", location.sequence());
		payload.put("location_updated_at", location.updatedAt());

		Map<String, Object> event = new LinkedHashMap<>();
		event.put("event_id", UUID.randomUUID());
		event.put("event_type", "RIDER_LOCATION");
		event.put("aggregate_type", "RIDER");
		event.put("aggregate_id", location.riderId());
		event.put("occurred_at", clock.instant());
		event.put("schema_version", 1);
		event.put("payload", payload);

		redis.convertAndSend(properties.trackingChannel(), mapper.writeValueAsString(event));
	}

	public void riderOffline(UUID riderId) {
		Map<String, Object> event = new LinkedHashMap<>();
		event.put("event_id", UUID.randomUUID());
		event.put("event_type", "RIDER_OFFLINE");
		event.put("aggregate_type", "RIDER");
		event.put("aggregate_id", riderId);
		event.put("occurred_at", clock.instant());
		event.put("schema_version", 1);
		event.put("payload", Map.of("rider_id", riderId));

		redis.convertAndSend(properties.trackingChannel(), mapper.writeValueAsString(event));
	}
}
