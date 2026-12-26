package com.acciora.dispatch;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.application.DispatchAssignmentService;
import com.acciora.dispatch.application.DispatchJobStore;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.OfferStatus;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Transactional
class DispatchAssignmentIT extends IntegrationTestSupport {

	private static final double LAT = 21.1458;

	private static final double LNG = 79.0882;

	@Autowired private DispatchAssignmentService assignment;
	@Autowired private DispatchJobStore store;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderOfferRepository offers;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private OrderRepository orders;
	@Autowired private RiderRepository riders;
	@Autowired private RiderLocationStore locations;
	@Autowired private JdbcTemplate jdbc;

	private Order order;
	private DispatchJob job;
	private UUID leaseToken;

	@BeforeEach
	void setUp() {
		User buyer = users.save(new User("assignment-buyer@example.com", "hash", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("assignment-owner@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", LAT, LNG, null));
		order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		order.confirmPayment(Instant.now());
		order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
		orders.saveAndFlush(order);
		job = jobs.saveAndFlush(new DispatchJob(order));
		leaseToken = UUID.randomUUID();
		store.claim(order.getId(), leaseToken, Instant.now(), Instant.now().plusSeconds(30)).orElseThrow();
	}

	@Test
	void shouldCreateOfferForNearestEligibleRider() {
		Rider near = rider(true, 2);
		Rider far = rider(true, 2);
		locations.update(far.getId(), LAT + 0.05, LNG, null, Duration.ofSeconds(60));
		locations.update(near.getId(), LAT + 0.001, LNG, null, Duration.ofSeconds(60));

		boolean offered = assignment.createOffer(order.getId(), job.getId(), leaseToken);

		assertTrue(offered);
		var stored = offers.findAll();
		assertEquals(1, stored.size());
		assertEquals(near.getId(), stored.getFirst().getRider().getId());
		assertEquals(OfferStatus.PENDING, stored.getFirst().getStatus());
		assertEquals(1, stored.getFirst().getAttemptNumber());
		assertNotNull(stored.getFirst().getExpiresAt());
		assertEquals("OFFER_PENDING", jdbc.queryForObject(
				"SELECT status FROM dispatch_jobs WHERE id = ?", String.class, job.getId()));
		assertNull(jdbc.queryForObject("SELECT lease_token FROM dispatch_jobs WHERE id = ?", UUID.class,
				job.getId()));
	}

	@Test
	void shouldExcludeRidersAlreadyAttemptedInTheCycle() {
		Rider near = rider(true, 2);
		Rider far = rider(true, 2);
		locations.update(far.getId(), LAT + 0.02, LNG, null, Duration.ofSeconds(60));
		locations.update(near.getId(), LAT + 0.001, LNG, null, Duration.ofSeconds(60));
		assertTrue(assignment.createOffer(order.getId(), job.getId(), leaseToken));
		offers.flush();
		jdbc.update("UPDATE rider_offers SET status = 'EXPIRED'");
		jdbc.update("UPDATE dispatch_jobs SET status = 'WAITING_FOR_RIDER' WHERE id = ?", job.getId());
		UUID secondLease = UUID.randomUUID();
		store.claim(order.getId(), secondLease, Instant.now(), Instant.now().plusSeconds(30)).orElseThrow();

		assertTrue(assignment.createOffer(order.getId(), job.getId(), secondLease));

		var stored = offers.findAll();
		assertEquals(2, stored.size());
		assertTrue(stored.stream().anyMatch(offer -> offer.getRider().getId().equals(far.getId())
				&& offer.getAttemptNumber() == 2));
	}

	@Test
	void shouldNotStackAnotherPendingOfferOnRiderWhoAlreadyHasOne() {
		Rider near = rider(true, 2);
		Rider far = rider(true, 2);
		locations.update(far.getId(), LAT + 0.02, LNG, null, Duration.ofSeconds(60));
		locations.update(near.getId(), LAT + 0.001, LNG, null, Duration.ofSeconds(60));
		assertTrue(assignment.createOffer(order.getId(), job.getId(), leaseToken));

		User buyer2 = users.save(new User("assignment-buyer2@example.com", "hash", Role.CUSTOMER, true));
		Customer customer2 = customers.save(new Customer(buyer2, "Buyer2"));
		User owner2 = users.save(new User("assignment-owner2@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant2 = restaurants.save(new Restaurant(owner2, "Kitchen2", LAT, LNG, null));
		Order secondOrder = orders.saveAndFlush(
				new Order(customer2, restaurant2, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		secondOrder.confirmPayment(Instant.now());
		secondOrder.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
		orders.saveAndFlush(secondOrder);
		DispatchJob secondJob = jobs.saveAndFlush(new DispatchJob(secondOrder));
		UUID secondLease = UUID.randomUUID();
		store.claim(secondOrder.getId(), secondLease, Instant.now(), Instant.now().plusSeconds(30)).orElseThrow();

		assertTrue(assignment.createOffer(secondOrder.getId(), secondJob.getId(), secondLease));

		var secondOffer = offers.findAll().stream()
				.filter(offer -> offer.getOrder().getId().equals(secondOrder.getId()))
				.findFirst().orElseThrow();
		assertEquals(far.getId(), secondOffer.getRider().getId(),
				"a rider with a pending offer must not receive another offer while other riders are eligible");
	}

	@Test
	void shouldReturnFalseWhenNoCandidateIsAvailable() {
		assertFalse(assignment.createOffer(order.getId(), job.getId(), leaseToken));
		assertEquals(0, offers.count());
	}

	@Test
	void shouldNotDispatchUnpaidOrUnacceptedOrder() {
		User buyer = users.save(new User("assignment-placed-buyer@example.com", "hash", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("assignment-placed-owner@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", LAT, LNG, null));
		Order placed = orders.saveAndFlush(
				new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		DispatchJob placedJob = jobs.saveAndFlush(new DispatchJob(placed));

		rider(true, 2);

		assertFalse(assignment.createOffer(placed.getId(), placedJob.getId(), leaseToken));
		assertEquals(0, offers.count());

		placed.confirmPayment(Instant.now());
		orders.saveAndFlush(placed);

		assertFalse(assignment.createOffer(placed.getId(), placedJob.getId(), leaseToken));
		assertEquals(0, offers.count());
	}

	@Test
	void shouldRespectCapacityAndAvailability() {
		Rider busy = rider(true, 1);
		busy.setActiveAssignments(1);
		riders.saveAndFlush(busy);

		assertFalse(assignment.createOffer(order.getId(), job.getId(), leaseToken));
		assertEquals(0, offers.count());
	}

	@Test
	void shouldNotCreateDuplicateActionableOffer() {
		Rider rider = rider(true, 2);
		locations.update(rider.getId(), LAT + 0.001, LNG, null, Duration.ofSeconds(60));
		assertTrue(assignment.createOffer(order.getId(), job.getId(), leaseToken));

		jdbc.update("UPDATE dispatch_jobs SET status = 'WAITING_FOR_RIDER' WHERE id = ?", job.getId());
		UUID secondLease = UUID.randomUUID();
		store.claim(order.getId(), secondLease, Instant.now(), Instant.now().plusSeconds(30)).orElseThrow();

		assertTrue(assignment.createOffer(order.getId(), job.getId(), secondLease));
		assertEquals(1, offers.count());
	}

	private Rider rider(boolean available, int capacity) {
		User user = users.save(new User("rider-" + UUID.randomUUID() + "@example.com", "hash", Role.RIDER, true));
		Rider rider = riders.saveAndFlush(new Rider(user, "Rider", capacity));
		rider.updateAvailability(available);
		return riders.saveAndFlush(rider);
	}
}
