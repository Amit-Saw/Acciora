package com.acciora.infrastructure.observability;

import com.acciora.infrastructure.messaging.OutboxProperties;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.HistogramSnapshot;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Provides bounded, protected runtime diagnostics covering JVM, GC, container cgroup
 * limits, HikariCP pool utilization, dispatch backlog, and latency timers.
 */
@Service
public class RuntimeDiagnosticsService {

	private static final Logger log = LoggerFactory.getLogger(RuntimeDiagnosticsService.class);

	private final MeterRegistry registry;
	private final JdbcTemplate jdbc;
	private final StringRedisTemplate redis;
	private final OutboxProperties outboxProperties;
	private final Clock clock;
	private final long logIntervalMs;
	private final AtomicReference<Long> startupDurationMs = new AtomicReference<>(null);

	public RuntimeDiagnosticsService(MeterRegistry registry, JdbcTemplate jdbc, StringRedisTemplate redis,
			OutboxProperties outboxProperties, Clock clock,
			@Value("${acciora.diagnostics.log-interval-ms:0}") long logIntervalMs) {
		this.registry = registry;
		this.jdbc = jdbc;
		this.redis = redis;
		this.outboxProperties = outboxProperties;
		this.clock = clock;
		this.logIntervalMs = logIntervalMs;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void onReady(ApplicationReadyEvent event) {
		Duration timeTaken = event.getTimeTaken();
		if (timeTaken != null) {
			startupDurationMs.set(timeTaken.toMillis());
		}
	}

	@Scheduled(fixedDelayString = "${acciora.diagnostics.log-interval-ms:60000}")
	public void logPeriodicSnapshot() {
		if (logIntervalMs <= 0) {
			return;
		}
		Map<String, Object> snap = snapshot();
		log.info("diagnostics={}", snap);
	}

	public Map<String, Object> snapshot() {
		Map<String, Object> result = new LinkedHashMap<>();
		result.put("captured_at", clock.instant().toString());
		result.put("startup_duration_ms", startupDurationMs.get());
		result.put("cgroup", cgroupSnapshot());
		result.put("jvm", jvmSnapshot());
		result.put("hikari", hikariSnapshot());
		result.put("dependencies", dependencySnapshot());
		result.put("dispatch", dispatchSnapshot());
		result.put("timers", timersSnapshot());
		return result;
	}

	private Map<String, Object> cgroupSnapshot() {
		CgroupInfo info = CgroupInfoReader.read();
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("cpu_limit_cores", info.cpuLimitCores());
		map.put("cpu_throttled_periods", info.cpuThrottledPeriods());
		map.put("cpu_throttled_usec", info.cpuThrottledUsec());
		map.put("memory_limit_bytes", info.memoryLimitBytes());
		map.put("memory_current_bytes", info.memoryCurrentBytes());
		return map;
	}

	private Map<String, Object> jvmSnapshot() {
		MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
		MemoryUsage heap = memory.getHeapMemoryUsage();
		MemoryUsage nonHeap = memory.getNonHeapMemoryUsage();
		long gcCount = 0;
		long gcTimeMs = 0;
		for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
			long count = gc.getCollectionCount();
			long time = gc.getCollectionTime();
			if (count > 0) {
				gcCount += count;
			}
			if (time > 0) {
				gcTimeMs += time;
			}
		}
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("available_processors", Runtime.getRuntime().availableProcessors());
		map.put("process_cpu_usage", gaugeValue("process.cpu.usage"));
		map.put("system_cpu_usage", gaugeValue("system.cpu.usage"));
		map.put("heap_used_bytes", heap.getUsed());
		map.put("heap_committed_bytes", heap.getCommitted());
		map.put("heap_max_bytes", heap.getMax());
		map.put("non_heap_used_bytes", nonHeap.getUsed());
		map.put("gc_count", gcCount);
		map.put("gc_time_ms", gcTimeMs);
		map.put("thread_count", ManagementFactory.getThreadMXBean().getThreadCount());
		return map;
	}

	private Map<String, Object> hikariSnapshot() {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("active", gaugeValue("hikaricp.connections.active"));
		map.put("idle", gaugeValue("hikaricp.connections.idle"));
		map.put("pending", gaugeValue("hikaricp.connections.pending"));
		map.put("total", gaugeValue("hikaricp.connections"));
		map.put("max", gaugeValue("hikaricp.connections.max"));
		map.put("acquire_time", timerSummary("hikaricp.connections.acquire"));
		map.put("usage_time", timerSummary("hikaricp.connections.usage"));
		return map;
	}

	private Map<String, Object> dependencySnapshot() {
		Map<String, Object> map = new LinkedHashMap<>();
		long started = System.nanoTime();
		try {
			jdbc.queryForObject("SELECT 1", Integer.class);
			map.put("database_round_trip_ms", round((System.nanoTime() - started) / 1_000_000.0));
		}
		catch (RuntimeException exception) {
			map.put("database_round_trip_ms", null);
		}
		started = System.nanoTime();
		try {
			String response = redis.execute((RedisCallback<String>) connection -> connection.ping());
			map.put("redis_round_trip_ms", "PONG".equals(response)
					? round((System.nanoTime() - started) / 1_000_000.0) : null);
		}
		catch (RuntimeException exception) {
			map.put("redis_round_trip_ms", null);
		}
		return map;
	}

	private Map<String, Object> dispatchSnapshot() {
		Map<String, Object> map = new LinkedHashMap<>();
		Long streamLength = null;
		try {
			streamLength = redis.opsForStream().size(outboxProperties.streamKey());
		}
		catch (RuntimeException ignored) {
			// Unavailable if Redis is unreachable during diagnostics read.
		}
		map.put("stream_length", streamLength);
		try {
			Map<String, Object> jobRow = jdbc.queryForMap("""
					SELECT count(*) FILTER (WHERE status IN ('PENDING', 'WAITING_FOR_RIDER')) AS pending_jobs,
					       count(*) FILTER (WHERE status = 'PROCESSING') AS processing_jobs,
					       min(created_at) FILTER (WHERE status IN ('PENDING', 'WAITING_FOR_RIDER')) AS oldest_pending
					FROM dispatch_jobs
					""");
			map.put("pending_jobs", ((Number) jobRow.get("pending_jobs")).longValue());
			map.put("processing_jobs", ((Number) jobRow.get("processing_jobs")).longValue());
			Object oldest = jobRow.get("oldest_pending");
			Double oldestAgeSeconds = null;
			if (oldest instanceof Timestamp ts) {
				oldestAgeSeconds = Math.max(0.0,
						Duration.between(ts.toInstant(), clock.instant()).toMillis() / 1000.0);
			}
			map.put("oldest_pending_job_age_seconds", oldestAgeSeconds);
		}
		catch (RuntimeException ignored) {
			map.put("pending_jobs", null);
			map.put("processing_jobs", null);
			map.put("oldest_pending_job_age_seconds", null);
		}
		var signals = registry.find("acciora.dispatch.recovery.signals").counter();
		var duplicates = registry.find("acciora.dispatch.recovery.duplicates").counter();
		map.put("recovery_signals", signals == null ? 0.0 : signals.count());
		map.put("recovery_duplicates", duplicates == null ? 0.0 : duplicates.count());
		return map;
	}

	private Map<String, Object> timersSnapshot() {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("dispatch_worker", timerSummary("acciora.dispatch.worker.duration"));
		map.put("dispatch_recovery", timerSummary("acciora.dispatch.recovery.duration"));
		map.put("rider_location_redis", timerSummary("acciora.rider.location.redis.duration"));
		map.put("rider_location_publish", timerSummary("acciora.rider.location.publish.duration"));
		map.put("db_queries", timerSummary("acciora.db.query.duration"));
		map.put("http_server_requests", timerSummary("http.server.requests"));
		return map;
	}

	private Double gaugeValue(String name) {
		Gauge gauge = registry.find(name).gauge();
		if (gauge == null) {
			return null;
		}
		double value = gauge.value();
		return Double.isFinite(value) ? value : null;
	}

	private Map<String, Object> timerSummary(String name) {
		var timers = registry.find(name).timers();
		if (timers.isEmpty()) {
			return null;
		}
		long count = 0;
		double totalMs = 0;
		double maxMs = 0;
		for (Timer timer : timers) {
			count += timer.count();
			totalMs += timer.totalTime(TimeUnit.MILLISECONDS);
			maxMs = Math.max(maxMs, timer.max(TimeUnit.MILLISECONDS));
		}
		Map<String, Object> summary = new LinkedHashMap<>();
		summary.put("count", count);
		summary.put("mean_ms", count == 0 ? 0.0 : round(totalMs / count));
		summary.put("max_ms", round(maxMs));
		// Single timer snapshots carry percentiles when configured via publishPercentiles.
		if (timers.size() == 1) {
			HistogramSnapshot snapshot = timers.iterator().next().takeSnapshot();
			for (ValueAtPercentile percentile : snapshot.percentileValues()) {
				String key = "p" + (int) Math.round(percentile.percentile() * 100) + "_ms";
				summary.put(key, round(percentile.value(TimeUnit.MILLISECONDS)));
			}
		}
		return summary;
	}

	private static double round(double value) {
		return Math.round(value * 100.0) / 100.0;
	}
}
