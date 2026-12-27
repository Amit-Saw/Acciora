package com.acciora.dispatch.application;

import com.acciora.infrastructure.messaging.OutboxProperties;
import com.acciora.infrastructure.observability.PerformanceMetrics;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Safety net against lost stream notifications. It never assigns riders: it only
 * re-signals due jobs, and the worker's claim keeps duplicate signals harmless.
 */
@Component
@ConditionalOnProperty(name = "acciora.dispatch.enabled", havingValue = "true", matchIfMissing = true)
public class DispatchRecoveryScheduler {

	private static final int BATCH = 50;

	/**
	 * Stop re-signalling while the stream is backed up. The worker drains a
	 * message per second at best on a free instance, so unbounded signalling
	 * would starve every new order behind the backlog. Due jobs stay in
	 * PostgreSQL and are signalled once the queue drains.
	 */
	private static final int SIGNAL_BACKLOG_LIMIT = 100;

	private final DispatchJobStore store;

	private final StringRedisTemplate redis;

	private final OutboxProperties properties;

	private final Clock clock;

	private final long streamMaxLength;

	private final PerformanceMetrics metrics;

	public DispatchRecoveryScheduler(DispatchJobStore store, StringRedisTemplate redis,
			OutboxProperties properties, Clock clock,
			@Value("${acciora.dispatch.stream-max-length:10000}") long streamMaxLength,
			PerformanceMetrics metrics) {
		this.store = store;
		this.redis = redis;
		this.properties = properties;
		this.clock = clock;
		this.streamMaxLength = streamMaxLength;
		this.metrics = metrics;
	}

	@Scheduled(fixedDelayString = "${acciora.dispatch.recovery-interval-ms:2000}")
	public void recover() {
		recoverOnce();
	}

	public int recoverOnce() {
		long startedNanos = System.nanoTime();
		try {
			Instant now = clock.instant();
			store.reconcileMissingJobs(now, BATCH);
			store.recoverExpiredLeases(now);
			Long streamLength = redis.opsForStream().size(properties.streamKey());
			int signalled = 0;
			if (streamLength == null || streamLength < SIGNAL_BACKLOG_LIMIT) {
				for (UUID orderId : store.findDueOrderIds(now, BATCH)) {
					redis.opsForStream().add(StreamRecords.newRecord().in(properties.streamKey()).ofMap(Map.of(
							"event_id", UUID.randomUUID().toString(), "event_type", "DISPATCH_REQUESTED",
							"aggregate_id", orderId.toString(), "payload", "{}")));
					signalled++;
				}
			}
			// Bound Redis memory. Redis is disposable and PostgreSQL holds authoritative
			// job state, so a trimmed notification is regenerated on a later recovery pass.
			redis.opsForStream().trim(properties.streamKey(), streamMaxLength, true);
			metrics.recordRecoverySignals(signalled);
			return signalled;
		}
		finally {
			metrics.recordRecoveryDuration(Duration.ofNanos(System.nanoTime() - startedNanos));
		}
	}
}
