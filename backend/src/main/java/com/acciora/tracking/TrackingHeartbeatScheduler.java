package com.acciora.tracking;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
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
		Map<String, Object> data = Map.of("timestamp", clock.instant());
		registry.allEmitters().forEach(emitter -> registry.send(emitter, "heartbeat", data));
	}
}
