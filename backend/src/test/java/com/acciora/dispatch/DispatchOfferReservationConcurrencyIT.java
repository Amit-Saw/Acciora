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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DispatchOfferReservationConcurrencyIT extends IntegrationTestSupport {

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

	private final List<UUID> orderIds = new ArrayList<>();
	private final List<UUID> jobIds = new ArrayList<>();
	private final List<UUID> riderIds = new ArrayList<>();
	private final List<UUID> customerIds = new ArrayList<>();
	private final List<UUID> restaurantIds = new ArrayList<>();
	private final LinkedHashSet<UUID> userIds = new LinkedHashSet<>();

	@Test
	void overlappingDispatchJobsReserveAtMostRiderCapacityAndKeepNearestFirst() throws Exception {
		Rider nearest = rider(2, LAT + 0.001);
		Rider farther = rider(3, LAT + 0.02);
		List<DispatchJob> dispatchJobs = new ArrayList<>();
		Map<UUID, UUID> leaseTokens = new HashMap<>();
		for (int i = 0; i < 3; i++) {
			User buyer = user(Role.CUSTOMER);
			Customer customer = customers.save(new Customer(buyer, "Buyer"));
			customerIds.add(customer.getId());
			User owner = user(Role.RESTAURANT);
			Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", LAT, LNG, null));
			restaurantIds.add(restaurant.getId());
			Order order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR",
					21.2, 79.2, null));
			order.confirmPayment(Instant.now());
			order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
			orders.saveAndFlush(order);
			orderIds.add(order.getId());
			DispatchJob job = jobs.saveAndFlush(new DispatchJob(order));
			jobIds.add(job.getId());
			UUID leaseToken = UUID.randomUUID();
			store.claim(order.getId(), leaseToken, Instant.now(), Instant.now().plusSeconds(60)).orElseThrow();
			leaseTokens.put(job.getId(), leaseToken);
			dispatchJobs.add(job);
		}

		CountDownLatch start = new CountDownLatch(1);
		Map<UUID, Boolean> offered = new HashMap<>();
		try (var executor = Executors.newFixedThreadPool(dispatchJobs.size())) {
			var results = dispatchJobs.stream().map(job -> executor.submit(() -> {
				start.await();
				return assignment.createOffer(job.getOrder().getId(), job.getId(),
						leaseTokens.get(job.getId()));
			})).toList();
			start.countDown();
			for (int i = 0; i < results.size(); i++) {
				offered.put(dispatchJobs.get(i).getId(), results.get(i).get(30, TimeUnit.SECONDS));
			}
		}
		for (DispatchJob job : dispatchJobs) {
			if (Boolean.FALSE.equals(offered.get(job.getId()))) {
				UUID previousLease = leaseTokens.get(job.getId());
				Instant now = Instant.now();
				assertTrue(store.releaseForRetry(job.getId(), previousLease, now, "NO_ELIGIBLE_RIDER", now));
				UUID retryLease = UUID.randomUUID();
				store.claim(job.getOrder().getId(), retryLease, now, now.plusSeconds(60)).orElseThrow();
				assertTrue(assignment.createOffer(job.getOrder().getId(), job.getId(), retryLease));
			}
		}

		List<com.acciora.dispatch.domain.RiderOffer> created = offers.findAll().stream()
				.filter(offer -> dispatchJobs.stream().anyMatch(job -> job.getId().equals(offer.getDispatchJob().getId())))
				.toList();
		assertEquals(3, created.size());
		assertEquals(2, created.stream().filter(offer -> offer.getRider().getId().equals(nearest.getId())).count());
		assertEquals(1, created.stream().filter(offer -> offer.getRider().getId().equals(farther.getId())).count());
		assertTrue(created.stream().allMatch(offer -> offer.getStatus() == OfferStatus.PENDING));
	}

	@AfterEach
	void cleanUpCreatedFixtures() {
		riderIds.forEach(locations::remove);
		for (UUID jobId : jobIds) {
			jdbc.update("DELETE FROM rider_offers WHERE dispatch_job_id = ?", jobId);
			jdbc.update("DELETE FROM dispatch_jobs WHERE id = ?", jobId);
		}
		for (UUID orderId : orderIds) {
			jdbc.update("DELETE FROM order_status_history WHERE order_id = ?", orderId);
			jdbc.update("DELETE FROM orders WHERE id = ?", orderId);
		}
		riderIds.forEach(id -> jdbc.update("DELETE FROM riders WHERE id = ?", id));
		customerIds.forEach(id -> jdbc.update("DELETE FROM customers WHERE id = ?", id));
		restaurantIds.forEach(id -> jdbc.update("DELETE FROM restaurants WHERE id = ?", id));
		userIds.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
	}

	private Rider rider(int capacity, double latitude) {
		Rider rider = riders.saveAndFlush(new Rider(user(Role.RIDER), "Rider", capacity));
		rider.updateAvailability(true);
		rider = riders.saveAndFlush(rider);
		riderIds.add(rider.getId());
		locations.update(rider.getId(), latitude, LNG, null, Duration.ofSeconds(60));
		return rider;
	}

	private User user(Role role) {
		User user = users.saveAndFlush(new User(role.name().toLowerCase() + "-" + UUID.randomUUID() + "@example.com",
				"hash", role, true));
		userIds.add(user.getId());
		return user;
	}
}
