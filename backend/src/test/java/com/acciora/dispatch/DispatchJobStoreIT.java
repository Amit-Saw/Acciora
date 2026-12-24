package com.acciora.dispatch;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.application.DispatchJobStore;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Transactional
class DispatchJobStoreIT extends IntegrationTestSupport {

	@Autowired private DispatchJobStore store;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private OrderRepository orders;
	@Autowired private JdbcTemplate jdbc;

	private Order order;
	private DispatchJob job;

	@BeforeEach
	void setUp() {
		User buyer = users.save(new User("jobstore-buyer@example.com", "hash", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("jobstore-owner@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1, 79.1, null));
		order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		job = jobs.saveAndFlush(new DispatchJob(order));
	}

	@Test
	void shouldClaimJobOnlyOnceWhileLeaseIsActive() {
		Instant now = Instant.now();
		var first = store.claim(order.getId(), UUID.randomUUID(), now, now.plusSeconds(30));

		assertTrue(first.isPresent());
		assertEquals(1, first.get().attemptCount());
		assertTrue(store.claim(order.getId(), UUID.randomUUID(), now, now.plusSeconds(30)).isEmpty());
	}

	@Test
	void shouldReclaimExpiredLeaseWithNewToken() {
		Instant now = Instant.now();
		var first = store.claim(order.getId(), UUID.randomUUID(), now, now.plusSeconds(30)).orElseThrow();
		jdbc.update("UPDATE dispatch_jobs SET lease_until = now() - interval '1 second' WHERE id = ?", job.getId());

		var second = store.claim(order.getId(), UUID.randomUUID(), now, now.plusSeconds(30)).orElseThrow();

		assertNotEquals(first.leaseToken(), second.leaseToken());
		assertEquals(2, second.attemptCount());
	}

	@Test
	void shouldRejectStaleWorkerReleaseAfterLeaseReclaimed() {
		Instant now = Instant.now();
		var first = store.claim(order.getId(), UUID.randomUUID(), now, now.plusSeconds(30)).orElseThrow();
		jdbc.update("UPDATE dispatch_jobs SET lease_until = now() - interval '1 second' WHERE id = ?", job.getId());
		var second = store.claim(order.getId(), UUID.randomUUID(), now, now.plusSeconds(30)).orElseThrow();

		assertFalse(store.releaseForRetry(job.getId(), first.leaseToken(), now.plusSeconds(5), "STALE", now));
		assertEquals("PROCESSING", jdbc.queryForObject("SELECT status FROM dispatch_jobs WHERE id = ?",
				String.class, job.getId()));

		assertTrue(store.releaseForRetry(job.getId(), second.leaseToken(), now.plusSeconds(5),
				"RIDER_SELECTION_PENDING", now));
		assertEquals("WAITING_FOR_RIDER", jdbc.queryForObject("SELECT status FROM dispatch_jobs WHERE id = ?",
				String.class, job.getId()));
		assertEquals("RIDER_SELECTION_PENDING", jdbc.queryForObject(
				"SELECT last_failure_reason FROM dispatch_jobs WHERE id = ?", String.class, job.getId()));
		assertNotNull(jdbc.queryForObject("SELECT next_attempt_at FROM dispatch_jobs WHERE id = ?",
				java.sql.Timestamp.class, job.getId()));
		assertNull(jdbc.queryForObject("SELECT lease_token FROM dispatch_jobs WHERE id = ?", UUID.class,
				job.getId()));
	}

	@Test
	void shouldRecoverExpiredLeasesToPending() {
		Instant now = Instant.now();
		store.claim(order.getId(), UUID.randomUUID(), now, now.plusSeconds(30)).orElseThrow();
		jdbc.update("UPDATE dispatch_jobs SET lease_until = now() - interval '1 second' WHERE id = ?", job.getId());

		int recovered = store.recoverExpiredLeases(now);

		assertEquals(1, recovered);
		DispatchJob recoveredJob = jobs.findById(job.getId()).orElseThrow();
		assertEquals("PENDING", recoveredJob.getStatus().name());
		assertNull(recoveredJob.getLeaseToken());
	}

	@Test
	void shouldPrioritiseNeverAttemptedJobsOverRepeatedRetries() {
		Instant now = Instant.now();
		jdbc.update("""
				UPDATE dispatch_jobs SET status = 'WAITING_FOR_RIDER', last_attempt_at = ?,
				    next_attempt_at = ?, updated_at = ?
				WHERE id = ?
				""", java.sql.Timestamp.from(now.minusSeconds(60)), java.sql.Timestamp.from(now.minusSeconds(1)),
				java.sql.Timestamp.from(now.minusSeconds(120)), job.getId());
		User buyer = users.save(new User("jobstore-new-buyer@example.com", "hash", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("jobstore-new-owner@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1, 79.1, null));
		Order fresh = orders.saveAndFlush(
				new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		DispatchJob freshJob = jobs.saveAndFlush(new DispatchJob(fresh));

		assertEquals(java.util.List.of(fresh.getId()), store.findDueOrderIds(now, 1),
				"a never-attempted job must not starve behind repeatedly retried jobs");
		assertEquals("PENDING", freshJob.getStatus().name());
	}

	@Test
	void shouldListOnlyDueJobs() {
		Instant now = Instant.now();
		jdbc.update("""
				UPDATE dispatch_jobs SET status = 'WAITING_FOR_RIDER', next_attempt_at = ? WHERE id = ?
				""", java.sql.Timestamp.from(now.plusSeconds(3600)), job.getId());
		assertTrue(store.findDueOrderIds(now, 10).isEmpty());

		jdbc.update("UPDATE dispatch_jobs SET next_attempt_at = ? WHERE id = ?",
				java.sql.Timestamp.from(now.minusSeconds(1)), job.getId());

		assertEquals(java.util.List.of(order.getId()), store.findDueOrderIds(now, 10));
	}

	@Test
	void shouldNotClaimWaitingJobBeforeItsRetryTimeEvenWhenDuplicateSignalArrives() {
		Instant now = Instant.now();
		jdbc.update("""
				UPDATE dispatch_jobs
				SET status = 'WAITING_FOR_RIDER', next_attempt_at = ?
				WHERE id = ?
				""", java.sql.Timestamp.from(now.plusSeconds(30)), job.getId());

		assertTrue(store.claim(order.getId(), UUID.randomUUID(), now, now.plusSeconds(30)).isEmpty());
		assertEquals(0, jdbc.queryForObject("SELECT attempt_count FROM dispatch_jobs WHERE id = ?",
				Integer.class, job.getId()));
	}
}
