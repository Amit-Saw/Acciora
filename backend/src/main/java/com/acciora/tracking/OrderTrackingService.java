package com.acciora.tracking;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.acciora.shared.error.ServiceUnavailableException;

import java.util.UUID;

@Service
public class OrderTrackingService {

	private final TrackingSnapshotService snapshots;

	private final TrackingSubscriptionRegistry registry;

	private final TrackingProperties properties;

	public OrderTrackingService(TrackingSnapshotService snapshots, TrackingSubscriptionRegistry registry,
			TrackingProperties properties) {
		this.snapshots = snapshots;
		this.registry = registry;
		this.properties = properties;
	}

	/**
	 * Authorizes before any stream begins. The initial snapshot is authoritative;
	 * reconnecting clients recover state from it (no durable event replay).
	 */
	public SseEmitter subscribe(UUID orderId, Jwt jwt) {
		TrackingSnapshot snapshot = snapshots.authorizedSnapshot(orderId, jwt);
		SseEmitter emitter = new SseEmitter(properties.timeoutSeconds() * 1000L);
		if (!registry.register(orderId, emitter, jwt.getExpiresAt())) {
			throw new ServiceUnavailableException("TRACKING_UNAVAILABLE",
					"Too many tracking subscriptions for this order.");
		}
		emitter.onCompletion(() -> registry.unregister(orderId, emitter));
		emitter.onTimeout(() -> registry.unregister(orderId, emitter));
		emitter.onError(exception -> registry.unregister(orderId, emitter));

		registry.send(emitter, "snapshot", snapshot);
		if (snapshot.isTerminal()) {
			// Terminal orders need no further streaming.
			emitter.complete();
		}
		return emitter;
	}
}
