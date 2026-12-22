package com.acciora.tracking;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class TrackingHeartbeatTest {

	@Test
	void shouldCloseExpiredSubscriptionsBeforeSendingHeartbeats() throws Exception {
		TrackingSubscriptionRegistry registry = new TrackingSubscriptionRegistry(
				new TrackingProperties(15000, 300, 10));
		SseEmitter emitter = mock(SseEmitter.class);
		UUID orderId = UUID.randomUUID();
		registry.register(orderId, emitter, Instant.now().minusSeconds(1));
		TrackingHeartbeatScheduler scheduler = new TrackingHeartbeatScheduler(registry, Clock.systemUTC());

		scheduler.heartbeat();

		verify(emitter).complete();
		assertEquals(0, registry.subscriberCount(orderId));
	}
}
