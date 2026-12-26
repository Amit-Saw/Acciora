package com.acciora.dispatch.application;

import com.acciora.infrastructure.messaging.OutboxProperties;
import com.acciora.infrastructure.observability.PerformanceMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DispatchRecoverySchedulerTest {

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

	@Mock private DispatchJobStore store;
	@Mock private StringRedisTemplate redis;
	@Mock private StreamOperations<String, Object, Object> stream;

	private final OutboxProperties properties = new OutboxProperties("stream:dispatch", "channel:tracking", 10,
			30, 60);

	@Test
	void shouldNotAmplifyTheStreamWhileItIsBackedUp() {
		when(redis.opsForStream()).thenReturn(stream);
		when(stream.size("stream:dispatch")).thenReturn(500L);

		int signalled = new DispatchRecoveryScheduler(store, redis, properties, CLOCK, 10_000,
				new PerformanceMetrics(new SimpleMeterRegistry())).recoverOnce();

		assertEquals(0, signalled);
		verify(store).reconcileMissingJobs(CLOCK.instant(), 50);
		verify(store).recoverExpiredLeases(any());
		verify(stream, never()).add(any());
	}

	@Test
	void shouldSignalWhenTheStreamHasRoom() {
		when(redis.opsForStream()).thenReturn(stream);
		when(stream.size("stream:dispatch")).thenReturn(0L);
		UUID orderId = UUID.randomUUID();
		when(store.findDueOrderIds(any(), anyInt())).thenReturn(List.of(orderId));

		int signalled = new DispatchRecoveryScheduler(store, redis, properties, CLOCK, 10_000,
				new PerformanceMetrics(new SimpleMeterRegistry())).recoverOnce();

		assertEquals(1, signalled);
		verify(store).reconcileMissingJobs(CLOCK.instant(), 50);
		verify(stream).add(any());
	}
}
