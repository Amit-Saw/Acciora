package com.acciora.dispatch;

import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.application.DispatchJobClaim;
import com.acciora.dispatch.application.DispatchJobStore;
import com.acciora.dispatch.application.DispatchAssignmentService;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.infrastructure.messaging.OutboxProperties;
import com.acciora.infrastructure.messaging.OutboxPublisher;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * ACC-033 / G1 dispatch race and recovery verification against real PostgreSQL.
 * Fixtures are committed before concurrent transactions start; every test ends
 * with database integrity queries from docs/TESTING.md before cleanup.
 *
 * RACE coverage in this class: RACE-07, RACE-09, RACE-10, RACE-13, RACE-14,
 * RACE-16, RACE-18. RACE-05 and RACE-08 are covered concurrently by
 * OfferAcceptanceConcurrencyIT; RACE-01/02 by OrderCreationConcurrencyIT;
 * RACE-03 by PaymentWebhookConcurrencyIT; RACE-12 by DispatchStreamConsumerIT;
 * RACE-15 by RiderLocationStoreIT; RACE-17 by
 * OfferAcceptanceConcurrencyIT.shouldRejectLateAcceptanceWhenOfferExpiresDuringLockWait.
 */
@AutoConfigureMockMvc
class DispatchConcurrencyIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private RiderRepository riders;
	@Autowired private OrderRepository orders;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderOfferRepository offers;
	@Autowired private RiderAssignmentRepository assignments;
	@Autowired private RiderLocationStore locations;
	@Autowired private TokenService tokens;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private PlatformTransactionManager transactionManager;
	@Autowired private DispatchJobStore jobStore;
	@Autowired private DispatchAssignmentService dispatchAssignment;
	@Autowired private OutboxPublisher outboxPublisher;
	@Autowired private OutboxProperties outboxProperties;
	@Autowired private StringRedisTemplate redis;

	private final List<UUID> orderIds = new ArrayList<>();

	private final List<UUID> riderIds = new ArrayList<>();

	private final List<UUID> userIds = new ArrayList<>();

	@AfterEach
	void cleanUp() {
		riderIds.forEach(locations::remove);
		new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
			for (UUID orderId : orderIds) {
				jdbc.update("DELETE FROM outbox_events WHERE aggregate_id = ?", orderId);
				jdbc.update("DELETE FROM order_status_history WHERE order_id = ?", orderId);
				jdbc.update("DELETE FROM payments WHERE order_id = ?", orderId);
				jdbc.update("DELETE FROM idempotency_keys WHERE order_id = ?", orderId);
				jdbc.update("DELETE FROM rider_assignments WHERE order_id = ?", orderId);
				jdbc.update("DELETE FROM rider_offers WHERE order_id = ?", orderId);
				jdbc.update("DELETE FROM dispatch_jobs WHERE order_id = ?", orderId);
				jdbc.update("DELETE FROM orders WHERE id = ?", orderId);
			}
			for (UUID userId : userIds) {
				jdbc.update("DELETE FROM customers WHERE user_id = ?", userId);
				jdbc.update("DELETE FROM restaurants WHERE user_id = ?", userId);
				jdbc.update("DELETE FROM riders WHERE user_id = ?", userId);
			}
			for (UUID userId : userIds) {
				jdbc.update("DELETE FROM users WHERE id = ?", userId);
			}
		});
	}

	@Test
	void shouldEnforceCapacityForFiveSimultaneousAcceptsWithCapacityTwo() throws Exception {
		Fixture first = createAcceptedOrderWithOffer(2, Instant.now().plusSeconds(60), null);
		String riderToken = token(first.riderUser(), first.rider().getId());
		List<Fixture> fixtures = List.of(first,
				createAcceptedOrderWithOffer(2, Instant.now().plusSeconds(60), first.riderUser()),
				createAcceptedOrderWithOffer(2, Instant.now().plusSeconds(60), first.riderUser()),
				createAcceptedOrderWithOffer(2, Instant.now().plusSeconds(60), first.riderUser()),
				createAcceptedOrderWithOffer(2, Instant.now().plusSeconds(60), first.riderUser()));

		List<MvcResult> results = runConcurrently(
				fixtures.stream().<Callable<MvcResult>>map(fixture -> () -> accept(fixture, riderToken)).toList());

		List<Integer> statuses = results.stream().map(result -> result.getResponse().getStatus()).sorted().toList();
		List<String> bodies = results.stream()
				.map(result -> new String(result.getResponse().getContentAsByteArray(),
						java.nio.charset.StandardCharsets.UTF_8))
				.toList();
		assertEquals(List.of(200, 200, 409, 409, 409), statuses, bodies.toString());
		Set<String> assignmentIds = new HashSet<>();
		for (MvcResult result : results) {
			if (result.getResponse().getStatus() == 200) {
				assignmentIds.add(com.jayway.jsonpath.JsonPath.read(
						new String(result.getResponse().getContentAsByteArray(),
								java.nio.charset.StandardCharsets.UTF_8), "$.assignment_id"));
			}
		}
		assertEquals(2, assignmentIds.size());
		UUID riderId = first.rider().getId();
		assertEquals(2, jdbc.queryForObject("SELECT active_assignments FROM riders WHERE id = ?",
				Integer.class, riderId));
		assertEquals(2, jdbc.queryForObject(
				"SELECT count(*) FROM rider_assignments WHERE rider_id = ? AND status = 'ACTIVE'",
				Integer.class, riderId));
		assertEquals(2, jdbc.queryForObject(
				"SELECT count(*) FROM rider_assignments WHERE rider_id = ?", Integer.class, riderId),
				"Rejected accepts must not leave partial assignment records");
		assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM rider_offers WHERE rider_id = ? "
				+ "AND status = 'ACCEPTED'", Integer.class, riderId));
		assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM dispatch_jobs WHERE id IN "
				+ "(SELECT dispatch_job_id FROM rider_offers WHERE rider_id = ? AND status = 'ACCEPTED') "
				+ "AND status = 'ASSIGNED'", Integer.class, riderId));
		assertIntegrity();
	}

	@Test
	void shouldNeverLeaveActiveAssignmentForCancelledOrder() throws Exception {
		Fixture fixture = createAcceptedOrderWithOffer(2, Instant.now().plusSeconds(60), null);
		String riderToken = token(fixture.riderUser(), fixture.rider().getId());
		String restaurantToken = token(fixture.restaurantOwner(), fixture.restaurant().getId());

		List<MvcResult> results = runConcurrently(
				() -> accept(fixture, riderToken),
				() -> cancel(fixture, restaurantToken));

		int acceptStatus = results.get(0).getResponse().getStatus();
		int cancelStatus = results.get(1).getResponse().getStatus();
		assertEquals(200, cancelStatus);
		assertTrue(acceptStatus == 200 || acceptStatus == 409,
				"Acceptance must either commit before cancellation or be rejected afterwards");
		assertEquals("CANCELLED", jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class,
				fixture.order().getId()));
		assertEquals(0, jdbc.queryForObject(
				"SELECT count(*) FROM rider_assignments WHERE order_id = ? AND status = 'ACTIVE'",
				Integer.class, fixture.order().getId()));
		assertEquals(0, jdbc.queryForObject("SELECT active_assignments FROM riders WHERE id = ?",
				Integer.class, fixture.rider().getId()));
		if (acceptStatus == 200) {
			assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM rider_assignments WHERE order_id = ? "
					+ "AND status = 'CANCELLED' AND termination_reason = 'ORDER_CANCELLED'", Integer.class,
					fixture.order().getId()));
		}
		assertIntegrity();
	}

	@Test
	void shouldReleaseCapacityExactlyOnceForConcurrentRepeatedDelivery() throws Exception {
		Assigned fixture = createAssignedOrder(null, 1, true);
		String riderToken = token(fixture.riderUser(), fixture.rider().getId());
		update(riderToken, fixture.order().getId(), "PICKED_UP").andExpect(
				org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());

		List<MvcResult> results = runConcurrently(
				() -> update(riderToken, fixture.order().getId(), "DELIVERED").andReturn(),
				() -> update(riderToken, fixture.order().getId(), "DELIVERED").andReturn());

		List<Integer> statuses = results.stream().map(result -> result.getResponse().getStatus()).sorted().toList();
		assertEquals(List.of(200, 404), statuses);
		assertEquals(0, jdbc.queryForObject("SELECT active_assignments FROM riders WHERE id = ?",
				Integer.class, fixture.rider().getId()));
		assertEquals(1, jdbc.queryForObject(
				"SELECT count(*) FROM rider_assignments WHERE order_id = ? AND status = 'COMPLETED'",
				Integer.class, fixture.order().getId()));
		assertEquals(0, jdbc.queryForObject(
				"SELECT count(*) FROM rider_assignments WHERE order_id = ? AND status = 'ACTIVE'",
				Integer.class, fixture.order().getId()));
		assertIntegrity();
	}

	@Test
	void shouldKeepCounterConsistentWhenTwoOrdersReleaseSameRiderConcurrently() throws Exception {
		Assigned first = createAssignedOrder(null, 2, true);
		Assigned second = createAssignedOrder(first.riderUser(), 2, true);
		assertEquals(2, jdbc.queryForObject("SELECT active_assignments FROM riders WHERE id = ?",
				Integer.class, first.rider().getId()));
		String riderToken = token(first.riderUser(), first.rider().getId());
		update(riderToken, first.order().getId(), "PICKED_UP").andExpect(
				org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
		update(riderToken, second.order().getId(), "PICKED_UP").andExpect(
				org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());

		List<MvcResult> results = runConcurrently(
				() -> update(riderToken, first.order().getId(), "DELIVERED").andReturn(),
				() -> update(riderToken, second.order().getId(), "DELIVERED").andReturn());

		assertEquals(List.of(200, 200),
				results.stream().map(result -> result.getResponse().getStatus()).sorted().toList());
		assertEquals(0, jdbc.queryForObject("SELECT active_assignments FROM riders WHERE id = ?",
				Integer.class, first.rider().getId()));
		assertEquals(0, jdbc.queryForObject(
				"SELECT count(*) FROM rider_assignments WHERE rider_id = ? AND status = 'ACTIVE'",
				Integer.class, first.rider().getId()));
		assertIntegrity();
	}

	@Test
	void shouldAllowOnlyOneConcurrentWorkerToClaimAJob() throws Exception {
		Fixture fixture = createAcceptedOrderWithOffer(1, Instant.now().plusSeconds(60), null);
		jdbc.update("UPDATE dispatch_jobs SET status = 'PENDING' WHERE id = ?", fixture.job().getId());
		Instant now = Instant.now();

		List<Optional<DispatchJobClaim>> claims = runConcurrently(
				() -> claim(fixture.order().getId(), now),
				() -> claim(fixture.order().getId(), now));

		assertEquals(1, claims.stream().filter(Optional::isPresent).count());
		assertEquals(1, jdbc.queryForObject("SELECT attempt_count FROM dispatch_jobs WHERE id = ?",
				Integer.class, fixture.job().getId()));
	}

	@Test
	void shouldRecoverExpiredWorkerLeaseAndRejectStaleWorkerWrites() throws Exception {
		Fixture fixture = createAcceptedOrderWithOffer(1, Instant.now().plusSeconds(60), null);
		jdbc.update("UPDATE dispatch_jobs SET status = 'PENDING' WHERE id = ?", fixture.job().getId());
		Instant now = Instant.now();
		DispatchJobClaim crashed = claim(fixture.order().getId(), now).orElseThrow();
		jdbc.update("UPDATE dispatch_jobs SET lease_until = now() - interval '1 second' WHERE id = ?",
				fixture.job().getId());

		List<Optional<DispatchJobClaim>> claims = runConcurrently(
				() -> claim(fixture.order().getId(), now),
				() -> claim(fixture.order().getId(), now));

		List<DispatchJobClaim> recovered = claims.stream().flatMap(Optional::stream).toList();
		assertEquals(1, recovered.size());
		DispatchJobClaim newOwner = recovered.getFirst();
		assertNotEquals(crashed.leaseToken(), newOwner.leaseToken());
		assertEquals(2, newOwner.attemptCount());
		assertFalse(jobStore.releaseForRetry(fixture.job().getId(), crashed.leaseToken(),
				now.plusSeconds(5), "STALE_WORKER", now));
		assertEquals("PROCESSING", jdbc.queryForObject("SELECT status FROM dispatch_jobs WHERE id = ?",
				String.class, fixture.job().getId()));
		assertTrue(jobStore.releaseForRetry(fixture.job().getId(), newOwner.leaseToken(),
				now.plusSeconds(5), "RIDER_SELECTION_PENDING", now));
	}

	@Test
	void shouldRollBackOfferCreatedByWorkerAfterItsLeaseIsReclaimed() {
		Fixture fixture = createAcceptedOrderWithOffer(1, Instant.now().plusSeconds(60), null);
		jdbc.update("DELETE FROM rider_offers WHERE id = ?", fixture.offer().getId());
		jdbc.update("UPDATE dispatch_jobs SET status = 'PENDING' WHERE id = ?", fixture.job().getId());
		Instant now = Instant.now();
		DispatchJobClaim stale = claim(fixture.order().getId(), now).orElseThrow();
		jdbc.update("UPDATE dispatch_jobs SET lease_until = now() - interval '1 second' WHERE id = ?",
				fixture.job().getId());
		DispatchJobClaim owner = claim(fixture.order().getId(), Instant.now()).orElseThrow();

		assertThrows(IllegalStateException.class, () ->
				dispatchAssignment.createOffer(fixture.order().getId(), fixture.job().getId(), stale.leaseToken()));

		assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM rider_offers WHERE order_id = ?",
				Integer.class, fixture.order().getId()));
		assertEquals(owner.leaseToken(), jdbc.queryForObject("SELECT lease_token FROM dispatch_jobs WHERE id = ?",
				UUID.class, fixture.job().getId()));
		assertEquals("PROCESSING", jdbc.queryForObject("SELECT status FROM dispatch_jobs WHERE id = ?",
				String.class, fixture.job().getId()));
	}

	@Test
	void shouldRollBackOfferCreatedAfterLeaseExpiresWithoutReplacement() {
		Fixture fixture = createAcceptedOrderWithOffer(1, Instant.now().plusSeconds(60), null);
		jdbc.update("DELETE FROM rider_offers WHERE id = ?", fixture.offer().getId());
		jdbc.update("UPDATE dispatch_jobs SET status = 'PENDING' WHERE id = ?", fixture.job().getId());
		DispatchJobClaim stale = claim(fixture.order().getId(), Instant.now()).orElseThrow();
		jdbc.update("UPDATE dispatch_jobs SET lease_until = now() - interval '1 second' WHERE id = ?",
				fixture.job().getId());

		assertThrows(IllegalStateException.class, () ->
				dispatchAssignment.createOffer(fixture.order().getId(), fixture.job().getId(), stale.leaseToken()));

		assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM rider_offers WHERE order_id = ?",
				Integer.class, fixture.order().getId()));
		assertEquals("PROCESSING", jdbc.queryForObject("SELECT status FROM dispatch_jobs WHERE id = ?",
				String.class, fixture.job().getId()));
	}

	@Test
	void shouldReconcileMissingJobOnceAcrossConcurrentRecoveryWorkers() throws Exception {
		Fixture fixture = createAcceptedOrderWithOffer(1, Instant.now().plusSeconds(60), null);
		jdbc.update("DELETE FROM rider_offers WHERE id = ?", fixture.offer().getId());
		jdbc.update("DELETE FROM dispatch_jobs WHERE id = ?", fixture.job().getId());

		List<Integer> recovered = runConcurrently(
				() -> jobStore.reconcileMissingJobs(Instant.now(), 50),
				() -> jobStore.reconcileMissingJobs(Instant.now(), 50));

		assertEquals(1, recovered.stream().mapToInt(Integer::intValue).sum());
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM dispatch_jobs WHERE order_id = ?",
				Integer.class, fixture.order().getId()));
	}

	@Test
	void shouldPublishEachEventOnceWithConcurrentOutboxPublishers() throws Exception {
		List<UUID> eventIds = new ArrayList<>();
		Instant now = Instant.now();
		for (int index = 0; index < 20; index++) {
			UUID eventId = UUID.randomUUID();
			eventIds.add(eventId);
			jdbc.update("""
					INSERT INTO outbox_events (id, aggregate_type, aggregate_id, event_type, payload, status,
					 attempts, available_at, created_at)
					VALUES (?, 'ORDER', ?, 'DISPATCH_REQUESTED', '{"order_id":"race"}', 'PENDING', 0, ?, ?)
					""", eventId, UUID.randomUUID(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
		}
		try {
			List<Integer> published = runConcurrently(() -> outboxPublisher.publishBatch(),
					() -> outboxPublisher.publishBatch());

			// Other committed outbox rows may exist in the shared database; only this
			// test's events are asserted, and each must be claimed exactly once.
			assertTrue(published.stream().mapToInt(Integer::intValue).sum() >= 20);
			for (UUID eventId : eventIds) {
				assertEquals("PUBLISHED", jdbc.queryForObject("SELECT status FROM outbox_events WHERE id = ?",
						String.class, eventId));
				assertEquals(1, jdbc.queryForObject("SELECT attempts FROM outbox_events WHERE id = ?",
						Integer.class, eventId), "Only one publisher may claim an event");
			}
			Map<UUID, Integer> streamed = new java.util.HashMap<>();
			redis.opsForStream().range(outboxProperties.streamKey(), Range.unbounded()).forEach(record ->
					streamed.merge(UUID.fromString(String.valueOf(record.getValue().get("event_id"))), 1,
							Integer::sum));
			for (UUID eventId : eventIds) {
				assertEquals(1, streamed.getOrDefault(eventId, 0),
						"Each claimed event must reach the stream exactly once");
			}
		}
		finally {
			jdbc.update("DELETE FROM outbox_events WHERE id IN (SELECT unnest(?::uuid[]))",
					(Object) eventIds.toArray(UUID[]::new));
			redis.opsForStream().range(outboxProperties.streamKey(), Range.unbounded()).stream()
					.filter(record -> eventIds.contains(UUID.fromString(
							String.valueOf(record.getValue().get("event_id")))))
					.forEach(record -> redis.opsForStream().delete(outboxProperties.streamKey(), record.getId()));
		}
	}

	@Test
	void shouldAllowOnlyOneActiveAssignmentUnderConcurrentDirectPersistence() throws Exception {
		Fixture fixture = createAcceptedOrderWithOffer(1, Instant.now().plusSeconds(60), null);
		UUID secondOfferId = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO rider_offers (id, order_id, rider_id, dispatch_job_id, attempt_number, status,
				 distance_meters, created_at, expires_at)
				VALUES (?, ?, ?, ?, 2, 'EXPIRED', 200, now(), now() + interval '1 minute')
				""", secondOfferId, fixture.order().getId(), fixture.rider().getId(), fixture.job().getId());

		List<Boolean> inserted = runConcurrently(
				() -> insertActiveAssignment(fixture, fixture.offer().getId()),
				() -> insertActiveAssignment(fixture, secondOfferId));

		assertEquals(1, inserted.stream().filter(Boolean::booleanValue).count(),
				"The database must reject the second active assignment independently of application checks");
		assertEquals(1, jdbc.queryForObject(
				"SELECT count(*) FROM rider_assignments WHERE order_id = ? AND status = 'ACTIVE'",
				Integer.class, fixture.order().getId()));
		assertIntegrity();
	}

	private Boolean insertActiveAssignment(Fixture fixture, UUID offerId) {
		try {
			new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
				jdbc.update("""
						INSERT INTO rider_assignments (id, order_id, rider_id, offer_id, status, assigned_at)
						VALUES (?, ?, ?, ?, 'ACTIVE', now())
						""", UUID.randomUUID(), fixture.order().getId(), fixture.rider().getId(), offerId);
				jdbc.update("UPDATE riders SET active_assignments = active_assignments + 1 WHERE id = ?",
						fixture.rider().getId());
			});
			return true;
		}
		catch (org.springframework.dao.DataIntegrityViolationException expected) {
			return false;
		}
	}

	private Optional<DispatchJobClaim> claim(UUID orderId, Instant now) {
		return new TransactionTemplate(transactionManager).execute(tx -> jobStore.claim(orderId, UUID.randomUUID(),
				now, now.plusSeconds(30)));
	}

	private MvcResult accept(Fixture fixture, String token) throws Exception {
		return mvc.perform(post("/api/riders/{id}/offers/{offerId}/accept", fixture.rider().getId(),
				fixture.offer().getId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andReturn();
	}

	private MvcResult cancel(Fixture fixture, String token) throws Exception {
		return mvc.perform(post("/api/orders/{id}/status", fixture.order().getId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\":\"CANCELLED\",\"reason\":\"Evaluation race\"}"))
				.andReturn();
	}

	private org.springframework.test.web.servlet.ResultActions update(String token, UUID orderId, String target)
			throws Exception {
		return mvc.perform(post("/api/orders/{id}/status", orderId)
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\":\"" + target + "\"}"));
	}

	private String token(User user, UUID actorId) {
		return tokens.issue(user, actorId);
	}

	private Fixture createAcceptedOrderWithOffer(int riderCapacity, Instant offerExpiry, User sharedRiderUser) {
		return new TransactionTemplate(transactionManager).execute(tx -> {
			String suffix = UUID.randomUUID().toString();
			User buyer = users.save(new User("race-buyer-" + suffix + "@example.com", "unused", Role.CUSTOMER,
					true));
			userIds.add(buyer.getId());
			Customer customer = customers.save(new Customer(buyer, "Buyer"));
			User owner = users.save(new User("race-owner-" + suffix + "@example.com", "unused",
					Role.RESTAURANT, true));
			userIds.add(owner.getId());
			Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
			Order order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2,
					null));
			orderIds.add(order.getId());
			order.confirmPayment(Instant.now());
			order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
			orders.saveAndFlush(order);

			User riderUser = sharedRiderUser;
			Rider rider;
			if (riderUser == null) {
				riderUser = users.save(new User("race-rider-" + suffix + "@example.com", "unused", Role.RIDER,
						true));
				userIds.add(riderUser.getId());
				rider = riders.saveAndFlush(new Rider(riderUser, "Rider", riderCapacity));
				riderIds.add(rider.getId());
			}
			else {
				rider = riders.findByUserId(riderUser.getId()).orElseThrow();
			}
			rider.updateAvailability(true);
			riders.saveAndFlush(rider);
			locations.update(rider.getId(), 21.1459, 79.0883, null, Duration.ofSeconds(60));

			DispatchJob job = jobs.saveAndFlush(new DispatchJob(order));
			jdbc.update("UPDATE dispatch_jobs SET status = 'OFFER_PENDING' WHERE id = ?", job.getId());
			RiderOffer offer = offers.saveAndFlush(new RiderOffer(job, rider, 1, 100.0, Instant.now(),
					offerExpiry));

			return new Fixture(riderUser, rider, order, job, offer, owner, restaurant);
		});
	}

	/**
	 * Creates an order with an active assignment. When {@code ready} the order can
	 * be picked up; otherwise it is ACCEPTED.
	 */
	private Assigned createAssignedOrder(User sharedRiderUser, int riderCapacity, boolean ready) {
		return new TransactionTemplate(transactionManager).execute(tx -> {
			String suffix = UUID.randomUUID().toString();
			User buyer = users.save(new User("deliver-buyer-" + suffix + "@example.com", "unused",
					Role.CUSTOMER, true));
			userIds.add(buyer.getId());
			Customer customer = customers.save(new Customer(buyer, "Buyer"));
			User owner = users.save(new User("deliver-owner-" + suffix + "@example.com", "unused",
					Role.RESTAURANT, true));
			userIds.add(owner.getId());
			Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
			Order order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2,
					null));
			orderIds.add(order.getId());
			order.confirmPayment(Instant.now());
			order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
			if (ready) {
				order.transitionTo(OrderStatus.READY, Role.RESTAURANT, Instant.now(), null);
			}
			orders.saveAndFlush(order);

			User riderUser = sharedRiderUser;
			Rider rider;
			if (riderUser == null) {
				riderUser = users.save(new User("deliver-rider-" + suffix + "@example.com", "unused",
						Role.RIDER, true));
				userIds.add(riderUser.getId());
				rider = riders.saveAndFlush(new Rider(riderUser, "Rider", riderCapacity));
				riderIds.add(rider.getId());
			}
			else {
				rider = riders.findByUserId(riderUser.getId()).orElseThrow();
			}
			rider.updateAvailability(true);
			locations.update(rider.getId(), 21.1459, 79.0883, null, Duration.ofSeconds(60));

			DispatchJob job = jobs.saveAndFlush(new DispatchJob(order));
			jdbc.update("UPDATE dispatch_jobs SET status = 'ASSIGNED' WHERE id = ?", job.getId());
			Instant now = Instant.now();
			RiderOffer offer = offers.saveAndFlush(new RiderOffer(job, rider, 1, 100.0, now,
					now.plusSeconds(300)));
			RiderAssignment assignment = assignments.saveAndFlush(
					new RiderAssignment(order, rider, offer, now));
			rider.consumeCapacity();
			riders.saveAndFlush(rider);

			return new Assigned(riderUser, rider, order, assignment);
		});
	}

	private <T> List<T> runConcurrently(Callable<T> first, Callable<T> second) throws Exception {
		return runConcurrently(List.of(first, second));
	}

	private <T> List<T> runConcurrently(List<Callable<T>> tasks) throws Exception {
		try (var executor = Executors.newFixedThreadPool(tasks.size())) {
			CountDownLatch start = new CountDownLatch(1);
			List<java.util.concurrent.Future<T>> futures = tasks.stream()
					.map(task -> executor.submit(() -> {
						start.await();
						return task.call();
					})).toList();
			start.countDown();
			List<T> results = new ArrayList<>();
			for (var future : futures) {
				results.add(future.get(60, TimeUnit.SECONDS));
			}
			return results;
		}
	}

	/** Integrity queries from docs/TESTING.md, scoped to this test's fixtures. */
	private void assertIntegrity() {
		for (UUID riderId : riderIds) {
			assertEquals(0, count("""
					SELECT count(*) FROM riders
					WHERE id = ? AND (active_assignments < 0 OR active_assignments > capacity)
					""", riderId), "Capacity must stay within bounds for rider " + riderId);
			assertEquals(0, count("""
					SELECT count(*) FROM (
					  SELECT r.id FROM riders r
					  LEFT JOIN rider_assignments a ON a.rider_id = r.id AND a.status = 'ACTIVE'
					  WHERE r.id = ? GROUP BY r.id, r.active_assignments
					  HAVING r.active_assignments <> count(a.id)) inconsistent
					""", riderId), "Rider counter must match active assignments for " + riderId);
		}
		for (UUID orderId : orderIds) {
			assertEquals(0, count("""
					SELECT count(*) FROM (
					  SELECT order_id FROM rider_assignments
					  WHERE order_id = ? AND status = 'ACTIVE'
					  GROUP BY order_id HAVING count(*) > 1) duplicated
					""", orderId), "Order must never have multiple active assignments: " + orderId);
			assertEquals(0, count("""
					SELECT count(*) FROM orders o
					JOIN rider_assignments a ON a.order_id = o.id
					WHERE o.id = ? AND o.status IN ('DELIVERED', 'CANCELLED') AND a.status = 'ACTIVE'
					""", orderId), "Terminal order must not keep an active assignment: " + orderId);
		}
	}

	private int count(String sql, UUID id) {
		return jdbc.queryForObject(sql, Integer.class, id);
	}

	private record Fixture(User riderUser, Rider rider, Order order, DispatchJob job, RiderOffer offer,
			User restaurantOwner, Restaurant restaurant) {
	}

	private record Assigned(User riderUser, Rider rider, Order order, RiderAssignment assignment) {
	}
}
