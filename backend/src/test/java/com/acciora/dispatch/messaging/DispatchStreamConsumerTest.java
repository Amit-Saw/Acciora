package com.acciora.dispatch.messaging;

import com.acciora.infrastructure.messaging.OutboxProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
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

	@SuppressWarnings("unchecked")
	private ObjectProvider<DispatchMessageHandler> mockHandlerProvider() {
		ObjectProvider<DispatchMessageHandler> provider = mock(ObjectProvider.class);
		when(provider.getIfAvailable()).thenReturn(mock(DispatchMessageHandler.class));
		return provider;
	}
}
