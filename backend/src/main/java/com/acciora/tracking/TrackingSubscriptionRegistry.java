package com.acciora.tracking;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Bounded per-instance registry of SSE subscriptions. */
@Component
public class TrackingSubscriptionRegistry {

	private final Map<UUID, Set<SseEmitter>> subscriptions = new ConcurrentHashMap<>();

	public void register(UUID orderId, SseEmitter emitter) {
		subscriptions.computeIfAbsent(orderId, key -> ConcurrentHashMap.newKeySet()).add(emitter);
	}

	public void unregister(UUID orderId, SseEmitter emitter) {
		subscriptions.computeIfPresent(orderId, (key, emitters) -> {
			emitters.remove(emitter);
			return emitters.isEmpty() ? null : emitters;
		});
	}

	public Set<SseEmitter> emitters(UUID orderId) {
		return Set.copyOf(subscriptions.getOrDefault(orderId, Set.of()));
	}

	public List<SseEmitter> allEmitters() {
		List<SseEmitter> all = new ArrayList<>();
		subscriptions.values().forEach(all::addAll);
		return all;
	}

	public int subscriberCount(UUID orderId) {
		return subscriptions.getOrDefault(orderId, Set.of()).size();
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
