package com.acciora.dispatch.messaging;

import com.acciora.infrastructure.messaging.OutboxProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Component
@ConditionalOnProperty(name = "acciora.dispatch.enabled", havingValue = "true", matchIfMissing = true)
public class DispatchStreamConsumer {

	private static final Logger log = LoggerFactory.getLogger(DispatchStreamConsumer.class);

	public static final String GROUP = "dispatch-workers";

	private static final int READ_COUNT = 20;

	private static final Duration BLOCK = Duration.ofMillis(100);

	private static final Duration PENDING_MIN_IDLE = Duration.ofSeconds(30);

	private static final int MAX_IDLE_ROUNDS = 3;

	private int idleRounds;

	private int idleSkips;

	private final StringRedisTemplate redis;

	private final OutboxProperties properties;

	private final ObjectProvider<DispatchMessageHandler> handlerProvider;

	private final ThreadPoolTaskExecutor workerExecutor;

	private final String consumerName = "acciora-" + UUID.randomUUID();

	public DispatchStreamConsumer(StringRedisTemplate redis, OutboxProperties properties,
			ObjectProvider<DispatchMessageHandler> handlerProvider, ThreadPoolTaskExecutor workerExecutor) {
		this.redis = redis;
		this.properties = properties;
		this.handlerProvider = handlerProvider;
		this.workerExecutor = workerExecutor;
	}

	/**
	 * Idempotent group creation. A missing stream is tolerated: the group is
	 * created after the first message arrives (offset 0 still covers it).
	 */
	public void ensureGroup() {
		try {
			redis.opsForStream().createGroup(properties.streamKey(), ReadOffset.from("0"), GROUP);
		}
		catch (RuntimeException exception) {
			if (!hasCauseMessage(exception, "BUSYGROUP") && !hasCauseMessage(exception, "requires the key to exist")) {
				throw exception;
			}
		}
	}

	private static boolean hasCauseMessage(Throwable throwable, String fragment) {
		Throwable current = throwable;
		while (current != null) {
			String message = current.getMessage();
			if (message != null && message.contains(fragment)) {
				return true;
			}
			current = current.getCause();
		}
		return false;
	}

	private boolean streamIsEmpty() {
		Long size = redis.opsForStream().size(properties.streamKey());
		return size == null || size == 0;
	}

	@Scheduled(fixedDelayString = "${acciora.dispatch.consume-interval-ms:250}")
	public void poll() {
		DispatchMessageHandler handler = handlerProvider.getIfAvailable();
		if (handler == null) {
			return;
		}
		if (idleSkips > 0) {
			idleSkips--;
			return;
		}
		int processed = 0;
		if (!streamIsEmpty()) {
			ensureGroup();
			List<MapRecord<String, Object, Object>> records = redis.opsForStream().read(
					Consumer.from(GROUP, consumerName), StreamReadOptions.empty().count(READ_COUNT).block(BLOCK),
					StreamOffset.create(properties.streamKey(), ReadOffset.lastConsumed()));
			processed = processBatch(handler, records);
		}
		// Idle backoff (0.5s, 1s, then 2s) reduces command volume without delaying work:
		// activity resets it immediately.
		if (processed == 0) {
			idleRounds = Math.min(idleRounds + 1, MAX_IDLE_ROUNDS);
			idleSkips = (1 << idleRounds) - 1;
		}
		else {
			idleRounds = 0;
			idleSkips = 0;
		}
	}

	private int processBatch(DispatchMessageHandler handler, List<MapRecord<String, Object, Object>> records) {
		int processed = 0;
		int concurrency = workerExecutor.getMaxPoolSize();
		for (int start = 0; start < records.size(); start += concurrency) {
			int end = Math.min(start + concurrency, records.size());
			List<CompletableFuture<Boolean>> completions = records.subList(start, end).stream()
					.map(record -> CompletableFuture.supplyAsync(() -> process(handler, record), workerExecutor))
					.toList();
			for (CompletableFuture<Boolean> completion : completions) {
				if (completion.join()) {
					processed++;
				}
			}
		}
		return processed;
	}

	/**
	 * Periodically recover deliveries idle longer than the dispatch lease.
	 * Claimed messages are processed again, so handlers must stay idempotent.
	 */
	@Scheduled(fixedDelayString = "${acciora.dispatch.pending-recovery-interval-ms:30000}")
	public void recoverAbandonedMessages() {
		recoverPending(PENDING_MIN_IDLE);
	}

	public int recoverPending(Duration minIdle) {
		DispatchMessageHandler handler = handlerProvider.getIfAvailable();
		if (handler == null || streamIsEmpty()) {
			return 0;
		}
		ensureGroup();
		PendingMessages pending = redis.opsForStream().pending(properties.streamKey(), GROUP,
				Range.unbounded(), READ_COUNT);
		if (pending.isEmpty()) {
			return 0;
		}
		RecordId[] ids = pending.stream().map(message -> message.getId()).toArray(RecordId[]::new);
		List<MapRecord<String, Object, Object>> claimed = redis.opsForStream().claim(properties.streamKey(),
				GROUP, consumerName, minIdle, ids);
		int recovered = 0;
		for (MapRecord<String, Object, Object> record : claimed) {
			if (process(handler, record)) {
				recovered++;
			}
		}
		return recovered;
	}

	private boolean process(DispatchMessageHandler handler, MapRecord<String, Object, Object> record) {
		try {
			handler.handle(DispatchMessage.from(record.getValue()));
			redis.opsForStream().acknowledge(properties.streamKey(), GROUP, record.getId());
			// Redis is disposable: the result is durable in PostgreSQL, so drop the processed entry.
			redis.opsForStream().delete(properties.streamKey(), record.getId());
			return true;
		}
		catch (RuntimeException exception) {
			// Leave the message pending for a later claim; never acknowledge failed work.
			log.warn("Dispatch message {} failed and remains pending", record.getId());
			return false;
		}
	}
}
