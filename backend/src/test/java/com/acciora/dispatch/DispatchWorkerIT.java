package com.acciora.dispatch;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.application.DispatchWorker;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.messaging.DispatchMessage;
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
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Transactional
class DispatchWorkerIT extends IntegrationTestSupport {

	@Autowired private DispatchWorker worker;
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

	@BeforeEach
	void setUp() {
		User buyer = users.save(new User("worker-buyer@example.com", "hash", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("worker-owner@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
		order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		order.confirmPayment(Instant.now());
		order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
		orders.saveAndFlush(order);
		job = jobs.saveAndFlush(new DispatchJob(order));
	}

	@Test
	void shouldReleaseJobWithBackoffWhenNoRiderIsEligible() {
		worker.handle(new DispatchMessage(UUID.randomUUID(), "DISPATCH_REQUESTED", order.getId(), "{}"));

		Map<String, Object> processed = jdbc.queryForMap(
				"SELECT status, attempt_count, next_attempt_at, lease_token, last_failure_reason FROM dispatch_jobs WHERE id = ?",
				job.getId());
		assertEquals("WAITING_FOR_RIDER", processed.get("status"));
		assertEquals(1, ((Number) processed.get("attempt_count")).intValue());
		assertNotNull(processed.get("next_attempt_at"));
		assertNull(processed.get("lease_token"));
		assertEquals("NO_ELIGIBLE_RIDER", processed.get("last_failure_reason"));
	}

	@Test
	void shouldCreateDispatchJobAndOfferOnAcceptedOrderMessage() {
		User riderUser = users.save(new User("worker-rider@example.com", "hash", Role.RIDER, true));
		Rider rider = riders.saveAndFlush(new Rider(riderUser, "Rider", 2));
		rider.updateAvailability(true);
		riders.saveAndFlush(rider);
		locations.update(rider.getId(), 21.1459, 79.0883, null, Duration.ofSeconds(60));

		worker.handle(new DispatchMessage(UUID.randomUUID(), "ORDER_ACCEPTED", order.getId(), "{}"));

		assertEquals("OFFER_PENDING", jdbc.queryForObject(
				"SELECT status FROM dispatch_jobs WHERE order_id = ?", String.class, order.getId()));
		assertEquals(1, offers.count());
		assertEquals(rider.getId(), offers.findAll().getFirst().getRider().getId());
	}

	@Test
	void shouldIgnoreUnrelatedEventTypes() {
		worker.handle(new DispatchMessage(UUID.randomUUID(), "PAYMENT_CONFIRMED", order.getId(), "{}"));

		DispatchJob untouched = jobs.findById(job.getId()).orElseThrow();
		assertEquals("PENDING", untouched.getStatus().name());
		assertEquals(0, untouched.getAttemptCount());
	}

	@Test
	void shouldIgnoreMessagesWithoutAJob() {
		assertDoesNotThrow(() -> worker.handle(
				new DispatchMessage(UUID.randomUUID(), "DISPATCH_REQUESTED", UUID.randomUUID(), "{}")));
	}
}
