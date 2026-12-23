package com.acciora.dispatch.messaging;

import com.acciora.infrastructure.messaging.OutboxProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DispatchStreamConsumerTest {

	@Test
	@SuppressWarnings("unchecked")
	void shouldDoNoWorkWhenNoHandlerIsAvailable() {
		StringRedisTemplate redis = mock(StringRedisTemplate.class);
		ObjectProvider<DispatchMessageHandler> provider = mock(ObjectProvider.class);
		when(provider.getIfAvailable()).thenReturn(null);
		DispatchStreamConsumer consumer = new DispatchStreamConsumer(redis,
				new OutboxProperties("stream", "channel", 10, 30, 60), provider);

		consumer.poll();
		int recovered = consumer.recoverPending(Duration.ZERO);

		assertEquals(0, recovered);
		verifyNoInteractions(redis);
	}

	@Test
	@SuppressWarnings("unchecked")
	void shouldPropagateUnexpectedGroupCreationErrors() {
		StringRedisTemplate redis = mock(StringRedisTemplate.class);
		StreamOperations<String, Object, Object> stream = mock(StreamOperations.class);
		when(redis.opsForStream()).thenReturn(stream);
		when(stream.createGroup(anyString(), any(ReadOffset.class), anyString()))
				.thenThrow(new IllegalStateException("connection lost"));
		DispatchStreamConsumer consumer = new DispatchStreamConsumer(redis,
				new OutboxProperties("stream", "channel", 10, 30, 60), mockHandlerProvider());

		assertThrows(IllegalStateException.class, consumer::ensureGroup);
	}

	@Test
	@SuppressWarnings("unchecked")
	void shouldTolerateBusyGroupWrappedInCauseChain() {
		StringRedisTemplate redis = mock(StringRedisTemplate.class);
		StreamOperations<String, Object, Object> stream = mock(StreamOperations.class);
		when(redis.opsForStream()).thenReturn(stream);
		when(stream.createGroup(anyString(), any(ReadOffset.class), anyString())).thenThrow(
				new RuntimeException((String) null, new RuntimeException("BUSYGROUP Consumer Group name already exists")));
		DispatchStreamConsumer consumer = new DispatchStreamConsumer(redis,
				new OutboxProperties("stream", "channel", 10, 30, 60), mockHandlerProvider());

		consumer.ensureGroup();
	}

	@Test
	@SuppressWarnings("unchecked")
	void shouldBackOffWhileIdle() {
		StringRedisTemplate redis = mock(StringRedisTemplate.class);
		StreamOperations<String, Object, Object> stream = mock(StreamOperations.class);
		when(redis.opsForStream()).thenReturn(stream);
		when(stream.size("stream")).thenReturn(0L);
		DispatchStreamConsumer consumer = new DispatchStreamConsumer(redis,
				new OutboxProperties("stream", "channel", 10, 30, 60), mockHandlerProvider());

		for (int poll = 0; poll < 7; poll++) {
			consumer.poll();
		}

		// Idle polls are skipped with exponential backoff (up to 2 seconds) instead of hitting Redis.
		verify(stream, times(3)).size("stream");
	}

	@Test
	@SuppressWarnings("unchecked")
	void shouldResetBackoffAfterProcessingWork() {
		StringRedisTemplate redis = mock(StringRedisTemplate.class);
		StreamOperations<String, Object, Object> stream = mock(StreamOperations.class);
		when(redis.opsForStream()).thenReturn(stream);
		when(stream.size("stream")).thenReturn(0L);
		DispatchStreamConsumer consumer = new DispatchStreamConsumer(redis,
				new OutboxProperties("stream", "channel", 10, 30, 60), mockHandlerProvider());

		consumer.poll(); // idle: the next poll is skipped
		when(stream.size("stream")).thenReturn(1L);
		MapRecord<String, Object, Object> record = record();
		when(stream.read(any(Consumer.class), any(StreamReadOptions.class), any(StreamOffset.class)))
				.thenReturn(List.of(record));
		consumer.poll(); // skipped
		consumer.poll(); // processes one message and resets the backoff
		when(stream.size("stream")).thenReturn(0L);
		consumer.poll(); // runs immediately after work

		verify(stream, times(3)).size("stream");
		verify(stream, times(1)).read(any(Consumer.class), any(StreamReadOptions.class), any(StreamOffset.class));
	}

	@SuppressWarnings("unchecked")
	private MapRecord<String, Object, Object> record() {
		MapRecord<String, Object, Object> record = mock(MapRecord.class);
		when(record.getValue()).thenReturn(Map.of("event_id", UUID.randomUUID().toString(),
				"event_type", "DISPATCH_REQUESTED", "aggregate_id", UUID.randomUUID().toString(),
				"payload", "{}"));
		return record;
	}

	@SuppressWarnings("unchecked")
	private ObjectProvider<DispatchMessageHandler> mockHandlerProvider() {
		ObjectProvider<DispatchMessageHandler> provider = mock(ObjectProvider.class);
		when(provider.getIfAvailable()).thenReturn(mock(DispatchMessageHandler.class));
		return provider;
	}
}
