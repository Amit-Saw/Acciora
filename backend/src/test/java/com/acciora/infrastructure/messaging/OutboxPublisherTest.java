package com.acciora.infrastructure.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

	@Mock private OutboxEventStore store;
	@Mock private StringRedisTemplate redis;

	private final OutboxProperties properties = new OutboxProperties("stream:dispatch", "channel:tracking", 10,
			30, 60);

	@Test
	void shouldRouteTrackingEventsToPubSubChannel() {
		OutboxEvent event = new OutboxEvent(UUID.randomUUID(), "ORDER_READY", UUID.randomUUID(), "{}", 1);
		when(store.claimBatch(any(), any(), any(), eq(10))).thenReturn(List.of(event));
		when(store.markPublished(any(), any(), any())).thenReturn(true);

		int published = new OutboxPublisher(store, redis, properties, CLOCK).publishBatch();

		assertPublished(published);
		verify(redis).convertAndSend("channel:tracking", "{}");
		verify(redis, never()).opsForStream();
	}

	@Test
	@SuppressWarnings("unchecked")
	void shouldRouteDispatchEventsToStream() {
		OutboxEvent event = new OutboxEvent(UUID.randomUUID(), "DISPATCH_REQUESTED", UUID.randomUUID(), "{}", 1);
		StreamOperations<String, Object, Object> stream = mock(StreamOperations.class);
		when(store.claimBatch(any(), any(), any(), eq(10))).thenReturn(List.of(event));
		when(redis.opsForStream()).thenReturn(stream);
		when(stream.add(any())).thenReturn(org.springframework.data.redis.connection.stream.RecordId.of("0-1"));
		when(store.markPublished(any(), any(), any())).thenReturn(true);

		int published = new OutboxPublisher(store, redis, properties, CLOCK).publishBatch();

		assertPublished(published);
		verify(stream).add(any());
		verify(redis).convertAndSend("channel:tracking", "{}");
	}

	@Test
	@SuppressWarnings("unchecked")
	void shouldRecordFailureInsteadOfMarkingPublished() {
		OutboxEvent event = new OutboxEvent(UUID.randomUUID(), "DISPATCH_REQUESTED", UUID.randomUUID(), "{}", 1);
		StreamOperations<String, Object, Object> stream = mock(StreamOperations.class);
		when(store.claimBatch(any(), any(), any(), eq(10))).thenReturn(List.of(event));
		when(redis.opsForStream()).thenReturn(stream);
		when(stream.add(any())).thenThrow(new IllegalStateException("Redis unavailable"));

		int published = new OutboxPublisher(store, redis, properties, CLOCK).publishBatch();

		org.junit.jupiter.api.Assertions.assertEquals(0, published);
		verify(store).markFailed(eq(event.id()), any(), any(), any());
		verify(store, never()).markPublished(any(), any(), any());
	}

	@Test
	void shouldBackOffWhileNoEventsAreAvailable() {
		when(store.claimBatch(any(), any(), any(), eq(10))).thenReturn(List.of());
		OutboxPublisher publisher = new OutboxPublisher(store, redis, properties, CLOCK);

		publisher.publishPending();
		publisher.publishPending();
		publisher.publishPending();

		// Idle polls are skipped with exponential backoff instead of querying PostgreSQL every time.
		verify(store, times(2)).claimBatch(any(), any(), any(), eq(10));
	}

	private void assertPublished(int published) {
		org.junit.jupiter.api.Assertions.assertEquals(1, published);
	}
}
