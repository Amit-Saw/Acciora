package com.acciora.dispatch;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.application.DispatchWorker;
import com.acciora.dispatch.application.OfferExpirationService;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Transactional
class OfferExpirationIT extends IntegrationTestSupport {

	@Autowired private OfferExpirationService expiration;
	@Autowired private DispatchWorker worker;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private OrderRepository orders;
	@Autowired private RiderRepository riders;
	@Autowired private RiderLocationStore locations;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderOfferRepository offers;
	@Autowired private JdbcTemplate jdbc;

	private Order order;
	private DispatchJob job;
	private UUID expiredOfferId;

	@BeforeEach
	void setUp() {
		User buyer = users.save(new User("exp-buyer@example.com", "hash", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("exp-owner@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
		order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		order.confirmPayment(Instant.now());
		order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
		orders.saveAndFlush(order);
		job = jobs.saveAndFlush(new DispatchJob(order));
		jdbc.update("UPDATE dispatch_jobs SET status = 'OFFER_PENDING' WHERE id = ?", job.getId());

		Rider attempted = createRider("attempted", true);
		Instant now = Instant.now();
		expiredOfferId = offers
				.saveAndFlush(new com.acciora.dispatch.domain.RiderOffer(job, attempted, 1, 100.0,
						now.minusSeconds(60), now.minusSeconds(30)))
				.getId();
	}

	@Test
	void shouldExpireDueOfferAndRequestRedispatch() {
		int expired = expiration.expireDueOffers();

		assertEquals(1, expired);
		assertEquals("EXPIRED", jdbc.queryForObject("SELECT status FROM rider_offers WHERE id = ?", String.class,
				expiredOfferId));
		assertEquals("WAITING_FOR_RIDER", jdbc.queryForObject(
				"SELECT status FROM dispatch_jobs WHERE id = ?", String.class, job.getId()));
		assertNotNull(jdbc.queryForObject("SELECT next_attempt_at FROM dispatch_jobs WHERE id = ?",
				java.sql.Timestamp.class, job.getId()));
		assertEquals(1, outboxEvents());
	}

	@Test
	void shouldPreventDuplicateExpirationEffects() {
		assertEquals(1, expiration.expireDueOffers());
		assertEquals(0, expiration.expireDueOffers());

		assertEquals(1, outboxEvents());
		assertEquals("WAITING_FOR_RIDER", jdbc.queryForObject(
				"SELECT status FROM dispatch_jobs WHERE id = ?", String.class, job.getId()));
	}

	@Test
	void shouldNotExpireFutureOffer() {
		jdbc.update("UPDATE rider_offers SET expires_at = ? WHERE id = ?",
				java.sql.Timestamp.from(Instant.now().plusSeconds(30)), expiredOfferId);

		assertEquals(0, expiration.expireDueOffers());
		assertEquals("PENDING", jdbc.queryForObject("SELECT status FROM rider_offers WHERE id = ?", String.class,
				expiredOfferId));
		assertEquals("OFFER_PENDING", jdbc.queryForObject(
				"SELECT status FROM dispatch_jobs WHERE id = ?", String.class, job.getId()));
	}

	@Test
	void shouldRedispatchToNextEligibleRider() {
		Rider next = createRider("next", true);
		expiration.expireDueOffers();

		worker.handle(new DispatchMessage(UUID.randomUUID(), "DISPATCH_REQUESTED", order.getId(), "{}"));
		offers.flush();

		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM rider_offers WHERE order_id = ?"
				+ " AND status = 'PENDING'", Integer.class, order.getId()));
		var pending = jdbc.queryForMap("SELECT rider_id, attempt_number FROM rider_offers"
				+ " WHERE order_id = ? AND status = 'PENDING'", order.getId());
		assertEquals(next.getId(), pending.get("rider_id"));
		assertEquals(2, ((Number) pending.get("attempt_number")).intValue());
	}

	private Rider createRider(String name, boolean withLocation) {
		User user = users.save(new User(name + "-" + UUID.randomUUID() + "@example.com", "hash", Role.RIDER, true));
		Rider rider = riders.saveAndFlush(new Rider(user, name, 2));
		rider.updateAvailability(true);
		riders.saveAndFlush(rider);
		if (withLocation) {
			locations.update(rider.getId(), 21.1459, 79.0883, null, Duration.ofSeconds(60));
		}
		return rider;
	}

	private int outboxEvents() {
		return jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?"
				+ " AND event_type = 'DISPATCH_REQUESTED'", Integer.class, order.getId());
	}
}
