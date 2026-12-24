package com.acciora.tracking;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bounded per-instance registry of SSE subscriptions. Each subscription keeps
 * the authentication expiry so connections cannot outlive their token.
 */
@Component
public class TrackingSubscriptionRegistry {

	private final int maxPerOrder;

	private final Map<UUID, Map<SseEmitter, Instant>> subscriptions = new ConcurrentHashMap<>();

	public TrackingSubscriptionRegistry(TrackingProperties properties) {
		this.maxPerOrder = properties.maxSubscribersPerOrder();
	}

	public boolean register(UUID orderId, SseEmitter emitter, Instant expiresAt) {
		Map<SseEmitter, Instant> emitters = subscriptions.computeIfAbsent(orderId,
				key -> new ConcurrentHashMap<>());
		synchronized (emitters) {
			if (emitters.size() >= maxPerOrder) {
				return false;
			}
			emitters.put(emitter, expiresAt);
			return true;
		}
	}

	public void unregister(UUID orderId, SseEmitter emitter) {
		subscriptions.computeIfPresent(orderId, (key, emitters) -> {
			emitters.remove(emitter);
			return emitters.isEmpty() ? null : emitters;
		});
	}

	public Set<SseEmitter> emitters(UUID orderId) {
		return Set.copyOf(subscriptions.getOrDefault(orderId, Map.of()).keySet());
	}

	public List<SseEmitter> allEmitters() {
		List<SseEmitter> all = new ArrayList<>();
		subscriptions.values().forEach(emitters -> all.addAll(emitters.keySet()));
		return all;
	}

	public int subscriberCount(UUID orderId) {
		return subscriptions.getOrDefault(orderId, Map.of()).size();
	}

	public boolean hasSubscribers() {
		return !subscriptions.isEmpty();
	}

	public Map<UUID, List<SseEmitter>> expiredSubscriptions(Instant now) {
		Map<UUID, List<SseEmitter>> expired = new LinkedHashMap<>();
		subscriptions.forEach((orderId, emitters) -> emitters.forEach((emitter, expiresAt) -> {
			if (expiresAt != null && !expiresAt.isAfter(now)) {
				expired.computeIfAbsent(orderId, key -> new ArrayList<>()).add(emitter);
			}
		}));
		return expired;
	}

	public boolean send(SseEmitter emitter, String eventName, Object data) {
		try {
			emitter.send(SseEmitter.event().name(eventName).data(data, MediaType.APPLICATION_JSON));
			return true;
		}
		catch (IOException | IllegalStateException exception) {
			emitter.completeWithError(exception);
			return false;
		}
	}
}
