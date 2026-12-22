package com.acciora.dispatch;

import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@AutoConfigureMockMvc
class OfferAcceptanceConcurrencyIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private RiderRepository riders;
	@Autowired private OrderRepository orders;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderOfferRepository offers;
	@Autowired private RiderLocationStore locations;
	@Autowired private TokenService tokens;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private PlatformTransactionManager transactionManager;

	private final List<UUID> orderIds = new ArrayList<>();

	private final List<UUID> userIds = new ArrayList<>();

	@AfterEach
	void cleanUp() {
		new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
			for (UUID orderId : orderIds) {
				jdbc.update("DELETE FROM outbox_events WHERE aggregate_id = ?", orderId);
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
	void shouldCreateSingleAssignmentForDuplicateConcurrentAcceptance() throws Exception {
		Fixture fixture = createFixture(2, Instant.now().plusSeconds(30));
		String token = token(fixture.riderUser(), fixture.rider().getId());

		List<MvcResult> results = runConcurrently(
				() -> accept(fixture, token),
				() -> accept(fixture, token));

		List<String> bodies = new ArrayList<>();
		for (MvcResult result : results) {
			bodies.add(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
		}
		assertEquals(List.of(200, 200), results.stream().map(r -> r.getResponse().getStatus()).toList(),
				bodies.toString());
		Set<Object> assignmentIds = new HashSet<>();
		for (MvcResult result : results) {
			assignmentIds.add(com.jayway.jsonpath.JsonPath.read(
					result.getResponse().getContentAsString(), "$.assignment_id"));
		}
		assertEquals(1, assignmentIds.size());
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM rider_assignments WHERE order_id = ?",
				Integer.class, fixture.order().getId()));
		assertEquals(1, jdbc.queryForObject("SELECT active_assignments FROM riders WHERE id = ?",
				Integer.class, fixture.rider().getId()));
	}

	@Test
	void shouldNotExceedCapacityForConcurrentAcceptsBySameRider() throws Exception {
		Fixture first = createFixture(1, Instant.now().plusSeconds(30), true);
		Fixture second = createFixture(1, Instant.now().plusSeconds(30), true, first.riderUser());
		String token = token(first.riderUser(), first.rider().getId());

		List<Integer> statuses = runConcurrently(
				() -> accept(first, token),
				() -> accept(second, token)).stream().map(r -> r.getResponse().getStatus()).sorted().toList();

		assertEquals(List.of(200, 409), statuses);
		assertEquals(1, jdbc.queryForObject("SELECT active_assignments FROM riders WHERE id = ?",
				Integer.class, first.rider().getId()));
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM rider_assignments WHERE rider_id = ?",
				Integer.class, first.rider().getId()));
	}

	@Test
	void shouldRejectLateAcceptanceWhenOfferExpiresDuringLockWait() throws Exception {
		Fixture fixture = createFixture(2, Instant.now().plusSeconds(1));
		String token = token(fixture.riderUser(), fixture.rider().getId());
		CountDownLatch locked = new CountDownLatch(1);
		try (var executor = Executors.newSingleThreadExecutor()) {
			var holder = executor.submit(() -> new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
				jdbc.queryForObject("SELECT id FROM orders WHERE id = ? FOR UPDATE", UUID.class,
						fixture.order().getId());
				locked.countDown();
				try {
					// Hold the lock longer than the offer lifetime but below the 5s lock timeout.
					Thread.sleep(2000);
				}
				catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
				}
			}));
			assertTrue(locked.await(10, TimeUnit.SECONDS));
			assertEquals(409, accept(fixture, token).getResponse().getStatus());
			holder.get(20, TimeUnit.SECONDS);
		}
		assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM rider_assignments WHERE order_id = ?",
				Integer.class, fixture.order().getId()));
	}

	private MvcResult accept(Fixture fixture, String token) throws Exception {
		return mvc.perform(post("/api/riders/{id}/offers/{offerId}/accept", fixture.rider().getId(),
				fixture.offer().getId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andReturn();
	}

	private String token(User user, UUID actorId) {
		return tokens.issue(user, actorId);
	}

	private Fixture createFixture(int riderCapacity, Instant offerExpiry) {
		return createFixture(riderCapacity, offerExpiry, false);
	}

	private Fixture createFixture(int riderCapacity, Instant offerExpiry, boolean fresh) {
		return createFixture(riderCapacity, offerExpiry, fresh, null);
	}

	private Fixture createFixture(int riderCapacity, Instant offerExpiry, boolean fresh, User sharedRiderUser) {
		return new TransactionTemplate(transactionManager).execute(tx -> {
			String suffix = UUID.randomUUID().toString();
			User buyer = users.save(new User("race-buyer-" + suffix + "@example.com", "unused", Role.CUSTOMER,
					true));
			userIds.add(buyer.getId());
			Customer customer = customers.save(new Customer(buyer, "Buyer"));
			User owner = users.save(new User("race-owner-" + suffix + "@example.com", "unused", Role.RESTAURANT,
					true));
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

			return new Fixture(riderUser, rider, order, job, offer);
		});
	}

	private List<MvcResult> runConcurrently(Callable<MvcResult> first, Callable<MvcResult> second) throws Exception {
		try (var executor = Executors.newFixedThreadPool(2)) {
			var start = new CountDownLatch(1);
			var futures = List.of(first, second).stream().map(task -> executor.submit(() -> {
				start.await();
				return task.call();
			})).toList();
			start.countDown();

			List<MvcResult> results = new ArrayList<>();
			for (var future : futures) {
				results.add(future.get(30, TimeUnit.SECONDS));
			}
			return results;
		}
	}

	private record Fixture(User riderUser, Rider rider, Order order, DispatchJob job, RiderOffer offer) {
	}
}
