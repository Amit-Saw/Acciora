package com.acciora.dispatch.messaging;

import com.acciora.infrastructure.messaging.OutboxProperties;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Import(DispatchStreamConsumerIT.HandlerConfiguration.class)
class DispatchStreamConsumerIT extends IntegrationTestSupport {

	@Autowired private DispatchStreamConsumer consumer;
	@Autowired private StringRedisTemplate redis;
	@Autowired private OutboxProperties properties;
	@Autowired private RecordingHandler handler;

	@BeforeEach
	void setUp() {
		redis.delete(properties.streamKey());
		handler.reset();
		// The shared consumer backs off after idle scheduler runs; each test starts active.
		org.springframework.test.util.ReflectionTestUtils.setField(consumer, "idleSkips", 0);
		org.springframework.test.util.ReflectionTestUtils.setField(consumer, "idleRounds", 0);
	}

	@Test
	void shouldAcknowledgeProcessedMessage() {
		UUID eventId = addMessage();

		consumer.poll();

		assertEquals(1, handler.attempts());
		assertEquals(Set.of(eventId), handler.effects());
		assertEquals(0, pending());
		assertEquals(0, redis.opsForStream().size(properties.streamKey()),
				"acknowledged entries must not accumulate in Redis");
	}

	@Test
	void shouldKeepFailedMessagePendingAndRecoverAfterClaim() {
		addMessage();
		handler.failOnce();

		consumer.poll();

		assertEquals(1, handler.attempts());
		assertEquals(1, pending());

		int recovered = consumer.recoverPending(Duration.ZERO);

		assertEquals(1, recovered);
		assertEquals(2, handler.attempts());
		assertEquals(0, pending());
	}

	@Test
	void shouldNotDuplicateEffectsForRedeliveredMessages() {
		UUID eventId = addMessage();
		addMessage(eventId);
		handler.failOnce();

		consumer.poll();
		assertEquals(1, pending(), "the failed delivery stays pending while the second is acknowledged");

		consumer.recoverPending(Duration.ZERO);

		assertEquals(3, handler.attempts(), "two deliveries plus one recovery");
		assertEquals(Set.of(eventId), handler.effects(), "idempotent handler produced one effect");
		assertEquals(0, pending());
	}

	@Test
	void shouldDoNothingWhenStreamIsEmpty() {
		consumer.ensureGroup();
		assertEquals(0, consumer.recoverPending(Duration.ZERO));
		consumer.poll();
	}

	@Test
	void shouldRecreateConsumerGroupAfterStreamIsDeleted() {
		addMessage();
		consumer.poll();
		assertEquals(1, handler.attempts());

		redis.delete(properties.streamKey());
		addMessage();
		consumer.poll();

		assertEquals(2, handler.attempts());
		assertEquals(0, pending());
	}

	@Test
	void shouldNotRecoverWithoutPendingMessages() {
		addMessage();
		consumer.poll();

		assertEquals(0, consumer.recoverPending(Duration.ZERO));
	}

	@Test
	void shouldLeaveMalformedMessagesPending() {
		redis.opsForStream().add(StreamRecords.newRecord().in(properties.streamKey())
				.ofMap(Map.of("event_type", "DISPATCH_REQUESTED")));
		redis.opsForStream().add(StreamRecords.newRecord().in(properties.streamKey())
				.ofMap(Map.of("event_id", "not-a-uuid", "event_type", "DISPATCH_REQUESTED",
						"aggregate_id", UUID.randomUUID().toString())));

		consumer.poll();

		assertEquals(0, handler.attempts());
		assertEquals(2, pending());
		assertEquals(2, redis.opsForStream().size(properties.streamKey()),
				"unprocessed poison messages stay available for inspection");
	}

	private UUID addMessage() {
		UUID eventId = UUID.randomUUID();
		return addMessage(eventId);
	}

	private UUID addMessage(UUID eventId) {
		redis.opsForStream().add(StreamRecords.newRecord().in(properties.streamKey()).ofMap(Map.of(
				"event_id", eventId.toString(), "event_type", "DISPATCH_REQUESTED",
				"aggregate_id", UUID.randomUUID().toString(), "payload", "{}")));
		return eventId;
	}

	private long pending() {
		var summary = redis.opsForStream().pending(properties.streamKey(), DispatchStreamConsumer.GROUP);
		return (summary == null) ? 0 : summary.getTotalPendingMessages();
	}

	static class RecordingHandler implements DispatchMessageHandler {

		private final Set<UUID> effects = ConcurrentHashMap.newKeySet();

		private final AtomicInteger attempts = new AtomicInteger();

		private final AtomicInteger failuresToInject = new AtomicInteger();

		@Override
		public void handle(DispatchMessage message) {
			attempts.incrementAndGet();
			if (failuresToInject.getAndUpdate(value -> value > 0 ? value - 1 : 0) > 0) {
				throw new IllegalStateException("simulated processing failure");
			}
			effects.add(message.eventId());
		}

		int attempts() {
			return attempts.get();
		}

		Set<UUID> effects() {
			return effects;
		}

		void failOnce() {
			failuresToInject.set(1);
		}

		void reset() {
			effects.clear();
			attempts.set(0);
			failuresToInject.set(0);
		}
	}

	@TestConfiguration
	static class HandlerConfiguration {

		@Bean
		@org.springframework.context.annotation.Primary
		RecordingHandler recordingHandler() {
			return new RecordingHandler();
		}
	}
}
