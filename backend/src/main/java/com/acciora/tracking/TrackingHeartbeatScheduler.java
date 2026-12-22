package com.acciora.tracking;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

@Component
public class TrackingHeartbeatScheduler {

	private final TrackingSubscriptionRegistry registry;

	private final Clock clock;

	public TrackingHeartbeatScheduler(TrackingSubscriptionRegistry registry, Clock clock) {
		this.registry = registry;
		this.clock = clock;
	}

	@Scheduled(fixedDelayString = "${acciora.tracking.heartbeat-interval-ms:15000}")
	public void heartbeat() {
		Instant now = clock.instant();
		// Close connections whose authentication expired before refreshing the rest.
		registry.expiredSubscriptions(now).forEach((orderId, emitters) -> emitters.forEach(emitter -> {
			registry.send(emitter, "stream_error",
					Map.of("code", "TOKEN_EXPIRED", "message", "Authentication expired.", "retryable", false));
			emitter.complete();
			registry.unregister(orderId, emitter);
		}));
		Map<String, Object> data = Map.of("timestamp", now);
		registry.allEmitters().forEach(emitter -> registry.send(emitter, "heartbeat", data));
	}
}
