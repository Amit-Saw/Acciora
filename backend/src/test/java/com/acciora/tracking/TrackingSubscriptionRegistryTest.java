package com.acciora.tracking;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class TrackingSubscriptionRegistryTest {

	private final TrackingSubscriptionRegistry registry = new TrackingSubscriptionRegistry(
			new TrackingProperties(15000, 300, 1));

	@Test
	void shouldEnforcePerOrderSubscriberLimit() {
		UUID orderId = UUID.randomUUID();

		assertTrue(registry.register(orderId, mock(SseEmitter.class), Instant.now().plusSeconds(60)));
		assertFalse(registry.register(orderId, mock(SseEmitter.class), Instant.now().plusSeconds(60)));

		assertEquals(1, registry.subscriberCount(orderId));
	}

	@Test
	void shouldIdentifyOnlyExpiredSubscriptions() {
		UUID orderId = UUID.randomUUID();
		SseEmitter expired = mock(SseEmitter.class);
		SseEmitter active = mock(SseEmitter.class);
		registry.register(orderId, expired, Instant.parse("2026-01-01T00:00:00Z"));
		registry.register(orderId, active, Instant.parse("2030-01-01T00:00:00Z"));

		var result = registry.expiredSubscriptions(Instant.parse("2026-12-22T00:00:00Z"));

		assertEquals(List.of(expired), result.get(orderId));
	}

	@Test
	void shouldUnregisterCompletedEmitters() {
		UUID orderId = UUID.randomUUID();
		SseEmitter emitter = mock(SseEmitter.class);
		registry.register(orderId, emitter, Instant.now().plusSeconds(60));

		assertTrue(registry.hasSubscribers());
		registry.unregister(orderId, emitter);

		assertEquals(0, registry.subscriberCount(orderId));
		assertFalse(registry.hasSubscribers());
	}
}
