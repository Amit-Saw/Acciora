package com.acciora.infrastructure.messaging;

import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class TrackingEventIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private RiderRepository riders;
	@Autowired private OrderRepository orders;
	@Autowired private StringRedisTemplate redis;
	@Autowired private OutboxProperties properties;
	@Autowired private OutboxPublisher publisher;
	@Autowired private TrackingEventPublisher trackingPublisher;
	@Autowired private TokenService tokens;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private TransactionTemplate transactions;

	private final BlockingQueue<String> messages = new LinkedBlockingQueue<>();

	private RedisMessageListenerContainer container;

	private UUID orderId;
	private UUID customerId;
	private UUID restaurantId;
	private UUID customerUserId;
	private UUID restaurantUserId;
	private UUID riderUserId;
	private UUID riderId;

	@BeforeEach
	void setUp() {
		container = new RedisMessageListenerContainer();
		container.setConnectionFactory(redis.getConnectionFactory());
		container.addMessageListener(
				(message, pattern) -> messages.add(new String(message.getBody(), StandardCharsets.UTF_8)),
				new ChannelTopic(properties.trackingChannel()));
		container.afterPropertiesSet();
		container.start();

		transactions.executeWithoutResult(tx -> {
			String suffix = UUID.randomUUID().toString();
			User buyer = users.save(new User("track-buyer-" + suffix + "@example.com", "unused", Role.CUSTOMER,
					true));
			customerUserId = buyer.getId();
			Customer customer = customers.save(new Customer(buyer, "Buyer"));
			customerId = customer.getId();
			User owner = users.save(new User("track-owner-" + suffix + "@example.com", "unused", Role.RESTAURANT,
					true));
			restaurantUserId = owner.getId();
			Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
			restaurantId = restaurant.getId();
			orderId = orders
					.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null))
					.getId();
		});
	}

	@AfterEach
	void tearDown() {
		if (container != null) {
			container.stop();
		}
		transactions.executeWithoutResult(tx -> {
			jdbc.update("DELETE FROM outbox_events WHERE aggregate_id IN (?, ?)", orderId, riderId);
			jdbc.update("DELETE FROM orders WHERE id = ?", orderId);
			jdbc.update("DELETE FROM customers WHERE id = ?", customerId);
			jdbc.update("DELETE FROM restaurants WHERE id = ?", restaurantId);
			if (riderId != null) {
				jdbc.update("DELETE FROM riders WHERE id = ?", riderId);
			}
			if (riderUserId != null) {
				jdbc.update("DELETE FROM users WHERE id = ?", riderUserId);
			}
			jdbc.update("DELETE FROM users WHERE id IN (?, ?)", customerUserId, restaurantUserId);
		});
	}

	@Test
	void shouldPublishCommittedOrderEventsToTrackingChannel() throws Exception {
		transactions.executeWithoutResult(tx -> jdbc.update("""
				INSERT INTO outbox_events
				(id, aggregate_type, aggregate_id, event_type, payload, status, available_at, created_at)
				VALUES (?, 'ORDER', ?, 'ORDER_ACCEPTED', CAST('{"event_id":"%s","event_type":"ORDER_ACCEPTED","aggregate_id":"%s","payload":{"order_id":"%s"}}' AS jsonb), 'PENDING',
				        now() - interval '1 second', now())
				""".formatted(UUID.randomUUID(), orderId, orderId), UUID.randomUUID(), orderId));

		publisher.publishBatch();

		String message = awaitMessage(orderId.toString());
		assertTrue(message.contains("ORDER_ACCEPTED"));
	}

	@Test
	void shouldPublishRiderLocationEventsAfterAuthoritativeWrite() throws Exception {
		User riderUser = transactions
				.execute(tx -> users.save(new User("track-rider-" + UUID.randomUUID() + "@example.com", "unused",
						Role.RIDER, true)));
		riderUserId = riderUser.getId();
		Rider rider = transactions.execute(tx -> riders.saveAndFlush(new Rider(riderUser, "Rider", 2)));
		riderId = rider.getId();
		String token = tokens.issue(riderUser, rider.getId());

		mvc.perform(post("/api/riders/{id}/location", rider.getId())
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"lat\":21.15,\"lng\":79.09}"))
				.andExpect(status().isOk());

		String message = awaitMessage(rider.getId().toString());
		assertTrue(message.contains("RIDER_LOCATION"));
		assertTrue(message.contains("\"sequence\""));
		assertTrue(message.contains("\"lat\":21.15"));
	}

	@Test
	void shouldNotPublishUncommittedOrderEvents() throws Exception {
		assertThrows(IllegalStateException.class, () -> transactions.executeWithoutResult(tx -> {
			jdbc.update("""
					INSERT INTO outbox_events
					(id, aggregate_type, aggregate_id, event_type, payload, status, available_at, created_at)
					VALUES (?, 'ORDER', ?, 'ORDER_ACCEPTED', CAST('{}' AS jsonb), 'PENDING', now(), now())
					""", UUID.randomUUID(), orderId);
			throw new IllegalStateException("Roll back after writing the outbox event.");
		}));
		assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?",
				Integer.class, orderId));

		publisher.publishBatch();

		assertNoMessage(orderId.toString());
	}

	@Test
	void shouldPublishRiderOfflineNotifications() throws Exception {
		UUID offlineRider = UUID.randomUUID();

		trackingPublisher.riderOffline(offlineRider);

		String message = awaitMessage(offlineRider.toString());
		assertTrue(message.contains("RIDER_OFFLINE"));
	}

	private String awaitMessage(String fragment) throws InterruptedException {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
		StringBuilder seen = new StringBuilder();
		while (System.nanoTime() < deadline) {
			String message = messages.poll(200, TimeUnit.MILLISECONDS);
			if (message != null) {
				seen.append(message).append(" | ");
				if (message.contains(fragment)) {
					return message;
				}
			}
		}
		throw new AssertionError("No tracking message containing " + fragment + " within 5s. Seen: " + seen);
	}

	private void assertNoMessage(String fragment) throws InterruptedException {
		long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(500);
		while (System.nanoTime() < deadline) {
			String message = messages.poll(100, TimeUnit.MILLISECONDS);
			assertFalse(message != null && message.contains(fragment),
					"Uncommitted event must not be published: " + message);
		}
	}
}
