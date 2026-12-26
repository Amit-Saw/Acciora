package com.acciora.dispatch.messaging;

import com.acciora.infrastructure.messaging.OutboxProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DispatchStreamConsumerTest {

	private ThreadPoolTaskExecutor workerExecutor;

	@AfterEach
	void shutDownWorkerExecutor() {
		if (workerExecutor != null) {
			workerExecutor.shutdown();
		}
	}

	@Test
	@SuppressWarnings("unchecked")
	void shouldDoNoWorkWhenNoHandlerIsAvailable() {
		StringRedisTemplate redis = mock(StringRedisTemplate.class);
		ObjectProvider<DispatchMessageHandler> provider = mock(ObjectProvider.class);
		when(provider.getIfAvailable()).thenReturn(null);
		DispatchStreamConsumer consumer = newConsumer(redis, provider);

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
		DispatchStreamConsumer consumer = newConsumer(redis, mockHandlerProvider());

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
		DispatchStreamConsumer consumer = newConsumer(redis, mockHandlerProvider());

		consumer.ensureGroup();
	}

	@Test
	@SuppressWarnings("unchecked")
	void shouldBackOffWhileIdle() {
		StringRedisTemplate redis = mock(StringRedisTemplate.class);
		StreamOperations<String, Object, Object> stream = mock(StreamOperations.class);
		when(redis.opsForStream()).thenReturn(stream);
		when(stream.size("stream")).thenReturn(0L);
		DispatchStreamConsumer consumer = newConsumer(redis, mockHandlerProvider());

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
		DispatchStreamConsumer consumer = newConsumer(redis, mockHandlerProvider());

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

	@Test
	@SuppressWarnings("unchecked")
	void shouldProcessReadBatchWithBoundedConcurrency() throws Exception {
		StringRedisTemplate redis = mock(StringRedisTemplate.class);
		StreamOperations<String, Object, Object> stream = mock(StreamOperations.class);
		when(redis.opsForStream()).thenReturn(stream);
		when(stream.size("stream")).thenReturn(1L);
		MapRecord<String, Object, Object> firstRecord = record();
		MapRecord<String, Object, Object> secondRecord = record();
		MapRecord<String, Object, Object> thirdRecord = record();
		MapRecord<String, Object, Object> fourthRecord = record();
		when(stream.read(any(Consumer.class), any(StreamReadOptions.class), any(StreamOffset.class)))
				.thenReturn(List.of(firstRecord, secondRecord, thirdRecord, fourthRecord));

		CountDownLatch allWorkersStarted = new CountDownLatch(4);
		CountDownLatch release = new CountDownLatch(1);
		AtomicInteger active = new AtomicInteger();
		AtomicInteger maximumActive = new AtomicInteger();
		DispatchMessageHandler handler = message -> {
			maximumActive.accumulateAndGet(active.incrementAndGet(), Math::max);
			allWorkersStarted.countDown();
			try {
				if (!release.await(2, TimeUnit.SECONDS)) {
					throw new IllegalStateException("Timed out waiting for the other dispatch worker.");
				}
			}
			catch (InterruptedException exception) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException(exception);
			}
			finally {
				active.decrementAndGet();
			}
		};
		ObjectProvider<DispatchMessageHandler> provider = mock(ObjectProvider.class);
		when(provider.getIfAvailable()).thenReturn(handler);
		DispatchStreamConsumer consumer = newConsumer(redis, provider);
		var poller = Executors.newSingleThreadExecutor();

		try {
			var poll = poller.submit(consumer::poll);
			assertTrue(allWorkersStarted.await(2, TimeUnit.SECONDS),
					"the dispatch batch should start on the bounded worker pool");
			release.countDown();
			poll.get(2, TimeUnit.SECONDS);
		}
		finally {
			release.countDown();
			poller.shutdownNow();
			poller.awaitTermination(2, TimeUnit.SECONDS);
		}

		assertEquals(4, maximumActive.get());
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

	private DispatchStreamConsumer newConsumer(StringRedisTemplate redis,
			ObjectProvider<DispatchMessageHandler> provider) {
		workerExecutor = new ThreadPoolTaskExecutor();
		workerExecutor.setCorePoolSize(4);
		workerExecutor.setMaxPoolSize(4);
		workerExecutor.setQueueCapacity(0);
		workerExecutor.initialize();
		return new DispatchStreamConsumer(redis, new OutboxProperties("stream", "channel", 10, 30, 60), provider,
				workerExecutor);
	}
}
