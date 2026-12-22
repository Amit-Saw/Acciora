package com.acciora.dispatch.application;

import com.acciora.infrastructure.messaging.OutboxProperties;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Safety net against lost stream notifications. It never assigns riders: it only
 * re-signals due jobs, and the worker's claim keeps duplicate signals harmless.
 */
@Component
public class DispatchRecoveryScheduler {

	private static final int BATCH = 50;

	private final DispatchJobStore store;

	private final StringRedisTemplate redis;

	private final OutboxProperties properties;

	private final Clock clock;

	public DispatchRecoveryScheduler(DispatchJobStore store, StringRedisTemplate redis,
			OutboxProperties properties, Clock clock) {
		this.store = store;
		this.redis = redis;
		this.properties = properties;
		this.clock = clock;
	}

	@Scheduled(fixedDelayString = "${acciora.dispatch.recovery-interval-ms:2000}")
	public void recover() {
		recoverOnce();
	}

	public int recoverOnce() {
		Instant now = clock.instant();
		store.recoverExpiredLeases(now);
		int signalled = 0;
		for (UUID orderId : store.findDueOrderIds(now, BATCH)) {
			redis.opsForStream().add(StreamRecords.newRecord().in(properties.streamKey()).ofMap(Map.of(
					"event_id", UUID.randomUUID().toString(), "event_type", "DISPATCH_REQUESTED",
					"aggregate_id", orderId.toString(), "payload", "{}")));
			signalled++;
		}
		return signalled;
	}
}
