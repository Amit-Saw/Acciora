package com.acciora.infrastructure.messaging;

import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OutboxPublisherIT extends IntegrationTestSupport {

	@Autowired private OutboxPublisher publisher;
	@Autowired private StringRedisTemplate redis;
	@Autowired private OutboxProperties properties;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private TransactionTemplate transactions;
	@Autowired private OutboxEventStore store;

	private UUID orderId;
	private UUID customerId;
	private UUID restaurantId;
	private UUID customerUserId;
	private UUID restaurantUserId;

	@BeforeEach
	void setUp() {
		customerId = UUID.randomUUID();
		restaurantId = UUID.randomUUID();
		customerUserId = UUID.randomUUID();
		restaurantUserId = UUID.randomUUID();
		orderId = UUID.randomUUID();
		redis.delete(properties.streamKey());
		transactions.executeWithoutResult(tx -> {
			jdbc.update("""
					INSERT INTO users (id, email, password_hash, role, enabled, created_at, updated_at)
					VALUES (?, ?, 'hash', 'CUSTOMER', true, now(), now())
					""", customerUserId, "outbox-pub-customer-" + customerUserId + "@example.com");
			jdbc.update("""
					INSERT INTO users (id, email, password_hash, role, enabled, created_at, updated_at)
					VALUES (?, ?, 'hash', 'RESTAURANT', true, now(), now())
					""", restaurantUserId, "outbox-pub-restaurant-" + restaurantUserId + "@example.com");
			jdbc.update(
					"INSERT INTO customers (id, user_id, display_name, created_at) VALUES (?, ?, 'Buyer', now())",
					customerId, customerUserId);
			jdbc.update("""
					INSERT INTO restaurants (id, user_id, name, latitude, longitude, enabled, accepting_orders, created_at, updated_at)
					VALUES (?, ?, 'Kitchen', 21.1, 79.1, true, true, now(), now())
					""", restaurantId, restaurantUserId);
			jdbc.update("""
					INSERT INTO orders (id, customer_id, restaurant_id, status, payment_status, total, currency,
					                    delivery_latitude, delivery_longitude, pickup_latitude, pickup_longitude,
					                    created_at, updated_at, version)
					VALUES (?, ?, ?, 'ACCEPTED', 'PAID', 10.00, 'INR', 21.2, 79.2, 21.1, 79.1, now(), now(), 0)
					""", orderId, customerId, restaurantId);
		});
	}

	@AfterEach
	void cleanUp() {
		redis.delete(properties.streamKey());
		transactions.executeWithoutResult(tx -> {
			jdbc.update("DELETE FROM outbox_events WHERE aggregate_id = ?", orderId);
			jdbc.update("DELETE FROM orders WHERE id = ?", orderId);
			jdbc.update("DELETE FROM customers WHERE id = ?", customerId);
			jdbc.update("DELETE FROM restaurants WHERE id = ?", restaurantId);
			jdbc.update("DELETE FROM users WHERE id IN (?, ?)", customerUserId, restaurantUserId);
		});
	}

	@Test
	void shouldPublishDispatchEventToStreamAndMarkPublished() {
		UUID eventId = insertEvent("DISPATCH_REQUESTED");

		int published = publisher.publishBatch();

		assertTrue(published >= 1);
		var records = redis.opsForStream().range(properties.streamKey(),
				org.springframework.data.domain.Range.unbounded());
		assertNotNull(records);
		assertTrue(records.stream().anyMatch(record -> eventId.toString().equals(record.getValue().get("event_id"))));
		assertEquals("PUBLISHED", status(eventId));
		assertNotNull(jdbc.queryForObject("SELECT published_at FROM outbox_events WHERE id = ?",
				java.sql.Timestamp.class, eventId));
		assertEquals(0L, jdbc.queryForObject(
				"SELECT count(*) FROM outbox_events WHERE id = ? AND (lease_token IS NOT NULL OR lease_until IS NOT NULL)",
				Long.class, eventId));
	}

	@Test
	void shouldNotRepublishAlreadyPublishedEvents() {
		UUID eventId = insertEvent("DISPATCH_REQUESTED");
		publisher.publishBatch();
		long afterFirst = streamSize();

		int published = publisher.publishBatch();

		assertEquals(afterFirst, streamSize());
		assertEquals("PUBLISHED", status(eventId));
		assertTrue(published == 0 || published == countPending());
	}

	@Test
	void shouldKeepEventRecoverableWhenRedisPublicationFails() {
		UUID eventId = insertEvent("DISPATCH_REQUESTED");
		redis.opsForValue().set(properties.streamKey(), "not-a-stream");
		try {
			publisher.publishBatch();

			assertEquals("PENDING", status(eventId));
			assertNotNull(jdbc.queryForObject("SELECT last_error FROM outbox_events WHERE id = ?", String.class,
					eventId));
			assertEquals(1, jdbc.queryForObject("SELECT attempts FROM outbox_events WHERE id = ?", Integer.class,
					eventId));
		}
		finally {
			redis.delete(properties.streamKey());
		}
		jdbc.update("UPDATE outbox_events SET available_at = now() - interval '1 second' WHERE id = ?", eventId);

		publisher.publishBatch();

		assertEquals("PUBLISHED", status(eventId));
	}

	@Test
	void shouldReclaimExpiredProcessingLease() {
		UUID eventId = insertEvent("DISPATCH_REQUESTED");
		jdbc.update("""
				UPDATE outbox_events
				SET status = 'PROCESSING', lease_token = ?, lease_until = now() - interval '1 minute'
				WHERE id = ?
				""", UUID.randomUUID(), eventId);

		publisher.publishBatch();

		assertEquals("PUBLISHED", status(eventId));
		assertEquals(1, streamSize());
	}

	@Test
	void batchPublishUpdateMustRespectEachEventsLeaseToken() {
		UUID first = insertEvent("DISPATCH_REQUESTED");
		UUID second = insertEvent("ORDER_READY");
		UUID leaseToken = UUID.randomUUID();
		Instant now = Instant.now();
		List<OutboxEvent> claimed = store.claimBatch(leaseToken, now, now.plusSeconds(30), 10);
		assertEquals(2, claimed.size());
		assertTrue(claimed.stream().map(OutboxEvent::id).toList().containsAll(List.of(first, second)));

		OutboxEvent fencedEvent = claimed.getFirst();
		UUID replacementToken = UUID.randomUUID();
		jdbc.update("UPDATE outbox_events SET lease_token = ? WHERE id = ?", replacementToken, fencedEvent.id());

		int marked = store.markPublishedBatch(claimed.stream().map(OutboxEvent::id).toList(), leaseToken, now);

		assertEquals(1, marked);
		UUID stillOwnedEventId = claimed.stream().map(OutboxEvent::id)
				.filter(id -> !id.equals(fencedEvent.id())).findFirst().orElseThrow();
		assertEquals("PUBLISHED", status(stillOwnedEventId));
		assertEquals("PROCESSING", status(fencedEvent.id()));
		assertEquals(replacementToken, jdbc.queryForObject(
				"SELECT lease_token FROM outbox_events WHERE id = ?", UUID.class, fencedEvent.id()));
	}

	@Test
	void emptyPublishedBatchShouldNotIssueAnUpdate() {
		assertEquals(0, store.markPublishedBatch(List.of(), UUID.randomUUID(), Instant.now()));
	}

	@Test
	void failedEventUpdateMustRespectLeaseOwnership() {
		UUID eventId = insertEvent("DISPATCH_REQUESTED");
		UUID activeLeaseToken = UUID.randomUUID();
		jdbc.update("""
				UPDATE outbox_events
				SET status = 'PROCESSING', lease_token = ?, lease_until = now() + interval '1 minute'
				WHERE id = ?
				""", activeLeaseToken, eventId);

		boolean marked = store.markFailed(eventId, UUID.randomUUID(), Instant.now(), "stale worker");

		assertFalse(marked);
		assertEquals("PROCESSING", status(eventId));
		assertEquals(activeLeaseToken,
				jdbc.queryForObject("SELECT lease_token FROM outbox_events WHERE id = ?", UUID.class, eventId));
	}

	private UUID insertEvent(String eventType) {
		UUID id = UUID.randomUUID();
		transactions.executeWithoutResult(tx -> jdbc.update("""
				INSERT INTO outbox_events
				(id, aggregate_type, aggregate_id, event_type, payload, status, available_at, created_at)
				VALUES (?, 'ORDER', ?, ?, CAST('{}' AS jsonb), 'PENDING', now() - interval '1 second', now())
				""", id, orderId, eventType));
		return id;
	}

	private String status(UUID eventId) {
		return jdbc.queryForObject("SELECT status FROM outbox_events WHERE id = ?", String.class, eventId);
	}

	private long streamSize() {
		Long size = redis.opsForStream().size(properties.streamKey());
		return size == null ? 0 : size;
	}

	private int countPending() {
		return jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE status = 'PENDING'", Integer.class);
	}
}
