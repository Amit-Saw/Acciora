package com.acciora.dispatch.messaging;

import com.acciora.infrastructure.messaging.OutboxProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
