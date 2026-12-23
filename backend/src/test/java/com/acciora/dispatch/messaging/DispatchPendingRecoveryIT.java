package com.acciora.dispatch.messaging;

import com.acciora.infrastructure.messaging.OutboxProperties;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Import(DispatchPendingRecoveryIT.HandlerConfiguration.class)
@TestPropertySource(properties = {
		"acciora.dispatch.pending-recovery-interval-ms=100"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DispatchPendingRecoveryIT extends IntegrationTestSupport {

	@Autowired private DispatchStreamConsumer consumer;
	@Autowired private RecordingHandler handler;
	@Autowired private StringRedisTemplate redis;
	@Autowired private OutboxProperties properties;

	@Test
	void shouldAutomaticallyRecoverAndAcknowledgeFailedPendingDelivery() {
		UUID eventId = UUID.randomUUID();
		var recordId = redis.opsForStream().add(StreamRecords.newRecord().in(properties.streamKey()).ofMap(Map.of(
				"event_id", eventId.toString(), "event_type", "DISPATCH_REQUESTED",
				"aggregate_id", UUID.randomUUID().toString(), "payload", "{}")));

		// The startup scheduler may already have consumed an idle round; this test starts active.
		org.springframework.test.util.ReflectionTestUtils.setField(consumer, "idleSkips", 0);
		org.springframework.test.util.ReflectionTestUtils.setField(consumer, "idleRounds", 0);
		consumer.poll();
		assertEquals(1, handler.attempts.get());
		consumer.recoverAbandonedMessages();
		assertTrue(handler.effects.isEmpty(),
				"a fresh delivery must not be reclaimed while its worker may still hold a lease");
		// Age the isolated pending entry beyond the production lease, without a 30-second sleep.
		redis.execute((RedisCallback<Object>) connection -> connection.execute("XCLAIM",
				bytes(properties.streamKey()), bytes(DispatchStreamConsumer.GROUP), bytes("abandoned-worker"),
				bytes("0"), bytes(recordId.getValue()), bytes("IDLE"), bytes("31000"), bytes("JUSTID")));

		consumer.recoverAbandonedMessages();

		assertEquals(Set.of(eventId), handler.effects);
		assertEquals(0, redis.opsForStream().pending(properties.streamKey(), DispatchStreamConsumer.GROUP)
				.getTotalPendingMessages());
		assertEquals(2, handler.attempts.get());
	}

	private static byte[] bytes(String value) {
		return value.getBytes(StandardCharsets.UTF_8);
	}

	static class RecordingHandler implements DispatchMessageHandler {

		private final Set<UUID> effects = ConcurrentHashMap.newKeySet();
		private final AtomicInteger attempts = new AtomicInteger();

		@Override
		public void handle(DispatchMessage message) {
			if (attempts.incrementAndGet() == 1) {
				throw new IllegalStateException("injected transient failure");
			}
			effects.add(message.eventId());
		}
	}

	@TestConfiguration
	static class HandlerConfiguration {

		@Bean
		@Primary
		RecordingHandler recordingHandler() {
			return new RecordingHandler();
		}
	}
}
