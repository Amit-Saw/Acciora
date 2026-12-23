package com.acciora.infrastructure.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Shared Micrometer instrumentation for hot HTTP paths, dispatch processing,
 * Redis operations, and database queries.
 */
@Component
public class PerformanceMetrics {

	private final MeterRegistry registry;
	private final Timer workerDuration;
	private final Timer recoveryDuration;
	private final Counter recoverySignals;
	private final Counter recoveryDuplicates;
	private final Timer locationRedisDuration;
	private final Timer locationPublishDuration;

	public PerformanceMetrics(MeterRegistry registry) {
		this.registry = registry;
		this.workerDuration = timer(registry, "acciora.dispatch.worker.duration");
		this.recoveryDuration = timer(registry, "acciora.dispatch.recovery.duration");
		this.recoverySignals = Counter.builder("acciora.dispatch.recovery.signals").register(registry);
		this.recoveryDuplicates = Counter.builder("acciora.dispatch.recovery.duplicates").register(registry);
		this.locationRedisDuration = timer(registry, "acciora.rider.location.redis.duration");
		this.locationPublishDuration = timer(registry, "acciora.rider.location.publish.duration");
	}

	private static Timer timer(MeterRegistry registry, String name) {
		return Timer.builder(name)
				.publishPercentileHistogram()
				.register(registry);
	}

	public void recordWorkerDuration(Duration duration) {
		workerDuration.record(duration);
	}

	public void recordRecoveryDuration(Duration duration) {
		recoveryDuration.record(duration);
	}

	public void recordRecoverySignals(int count) {
		if (count > 0) {
			recoverySignals.increment(count);
		}
	}

	public void recordRecoveryDuplicates(int count) {
		if (count > 0) {
			recoveryDuplicates.increment(count);
		}
	}

	public void recordLocationRedisDuration(long nanos) {
		locationRedisDuration.record(nanos, TimeUnit.NANOSECONDS);
	}

	public void recordLocationPublishDuration(long nanos) {
		locationPublishDuration.record(nanos, TimeUnit.NANOSECONDS);
	}

	public void recordDbQuery(String operation, long nanos) {
		Timer.builder("acciora.db.query.duration")
				.tag("operation", operation)
				.publishPercentileHistogram()
				.register(registry)
				.record(nanos, TimeUnit.NANOSECONDS);
	}
}
