package com.acciora.infrastructure.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "acciora.dispatch.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {

	private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

	private static final Set<String> STREAM_EVENT_TYPES = Set.of("DISPATCH_REQUESTED", "ORDER_ACCEPTED");

	private static final int MAX_IDLE_ROUNDS = 3;

	private int idleRounds;

	private int idleSkips;

	private final OutboxEventStore store;

	private final StringRedisTemplate redis;

	private final OutboxProperties properties;

	private final Clock clock;

	public OutboxPublisher(OutboxEventStore store, StringRedisTemplate redis, OutboxProperties properties,
			Clock clock) {
		this.store = store;
		this.redis = redis;
		this.properties = properties;
		this.clock = clock;
	}

	@Scheduled(fixedDelayString = "${acciora.outbox.poll-interval-ms:250}")
	public void publishPending() {
		if (idleSkips > 0) {
			idleSkips--;
			return;
		}
		int published = publishBatch();
		// Idle backoff (0.5s, 1s, then 2s) cuts database polling on quiet periods;
		// new events reset it immediately.
		if (published == 0) {
			idleRounds = Math.min(idleRounds + 1, MAX_IDLE_ROUNDS);
			idleSkips = (1 << idleRounds) - 1;
		}
		else {
			idleRounds = 0;
			idleSkips = 0;
		}
	}

	/**
	 * Claims a bounded batch with a lease, publishes, then marks delivered events
	 * in one fenced update. A crash between steps leaves a recoverable lease.
	 */
	public int publishBatch() {
		UUID leaseToken = UUID.randomUUID();
		Instant now = clock.instant();
		var claimed = store.claimBatch(leaseToken, now, now.plusSeconds(properties.leaseSeconds()),
				properties.batchSize());
		List<OutboxEvent> delivered = new ArrayList<>(claimed.size());
		for (OutboxEvent event : claimed) {
			try {
				deliver(event);
				delivered.add(event);
			}
			catch (RuntimeException exception) {
				Instant retryAt = retryAt(event);
				store.markFailed(event.id(), leaseToken, retryAt, truncate(exception.getMessage()));
				log.warn("Outbox event {} could not be published; retry at {}", event.id(), retryAt);
			}
		}
		if (delivered.isEmpty()) {
			return 0;
		}
		int published = store.markPublishedBatch(delivered.stream().map(OutboxEvent::id).toList(), leaseToken,
				clock.instant());
		if (published != delivered.size()) {
			log.warn("Delivered {} outbox events; only {} matched the active lease for publication",
					delivered.size(), published);
		}
		return published;
	}

	void deliver(OutboxEvent event) {
		// Tracking is an ephemeral fan-out: every committed order event is published
		// there, and dispatch events additionally travel through the durable stream.
		redis.convertAndSend(properties.trackingChannel(), event.payload());
		if (STREAM_EVENT_TYPES.contains(event.eventType())) {
			redis.opsForStream().add(StreamRecords.newRecord().in(properties.streamKey()).ofMap(
					Map.of("event_id", event.id().toString(), "event_type", event.eventType(),
							"aggregate_id", event.aggregateId().toString(), "payload", event.payload())));
		}
	}

	private static String truncate(String message) {
		return (message == null) ? null : message.substring(0, Math.min(500, message.length()));
	}

	private Instant retryAt(OutboxEvent event) {
		return clock.instant()
				.plusSeconds(Math.min(properties.maxRetrySeconds(), 1L << Math.min(event.attempts(), 6)));
	}
}
