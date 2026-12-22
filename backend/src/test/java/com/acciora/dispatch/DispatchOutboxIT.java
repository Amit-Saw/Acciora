package com.acciora.dispatch;

import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.infrastructure.messaging.OutboxEventWriter;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DispatchOutboxIT extends IntegrationTestSupport {

	@Autowired private JdbcTemplate jdbc;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private OrderRepository orders;
	@Autowired private OutboxEventWriter outbox;
	@Autowired private PlatformTransactionManager transactionManager;

	private TransactionTemplate transaction;
	private UUID orderId;
	private UUID customerId;
	private UUID restaurantId;
	private UUID customerUserId;
	private UUID restaurantUserId;

	@BeforeEach
	void setUp() {
		transaction = new TransactionTemplate(transactionManager);
		customerId = UUID.randomUUID();
		restaurantId = UUID.randomUUID();
		customerUserId = UUID.randomUUID();
		restaurantUserId = UUID.randomUUID();
		orderId = UUID.randomUUID();
		transaction.executeWithoutResult(tx -> {
			jdbc.update("""
					INSERT INTO users (id, email, password_hash, role, enabled, created_at, updated_at)
					VALUES (?, ?, 'hash', 'CUSTOMER', true, now(), now())
					""", customerUserId, "outbox-customer-" + customerUserId + "@example.com");
			jdbc.update("""
					INSERT INTO users (id, email, password_hash, role, enabled, created_at, updated_at)
					VALUES (?, ?, 'hash', 'RESTAURANT', true, now(), now())
					""", restaurantUserId, "outbox-restaurant-" + restaurantUserId + "@example.com");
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
		transaction.executeWithoutResult(tx -> {
			jdbc.update("DELETE FROM outbox_events WHERE aggregate_id = ?", orderId);
			jdbc.update("DELETE FROM dispatch_jobs WHERE order_id = ?", orderId);
			jdbc.update("DELETE FROM orders WHERE id = ?", orderId);
			jdbc.update("DELETE FROM customers WHERE id = ?", customerId);
			jdbc.update("DELETE FROM restaurants WHERE id = ?", restaurantId);
			jdbc.update("DELETE FROM users WHERE id IN (?, ?)", customerUserId, restaurantUserId);
		});
	}

	@Test
	void shouldCommitDispatchStateAndOutboxEventAtomically() {
		transaction.executeWithoutResult(tx -> {
			var order = orders.findById(orderId).orElseThrow();
			var job = jobs.save(new DispatchJob(order));
			outbox.dispatchRequested(orderId, job.getId(), Instant.now());
		});

		assertEquals(1, dispatchJobs());
		assertEquals(1, outboxEvents());
	}

	@Test
	void shouldRollBackDispatchStateAndOutboxEventTogether() {
		assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(tx -> {
			var order = orders.findById(orderId).orElseThrow();
			var job = jobs.save(new DispatchJob(order));
			outbox.dispatchRequested(orderId, job.getId(), Instant.now());
			throw new IllegalStateException("Abort after writing dispatch state and outbox event.");
		}));

		assertEquals(0, dispatchJobs());
		assertEquals(0, outboxEvents());
	}

	private int dispatchJobs() {
		return jdbc.queryForObject("SELECT count(*) FROM dispatch_jobs WHERE order_id = ?", Integer.class, orderId);
	}

	private int outboxEvents() {
		return jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?", Integer.class,
				orderId);
	}
}
