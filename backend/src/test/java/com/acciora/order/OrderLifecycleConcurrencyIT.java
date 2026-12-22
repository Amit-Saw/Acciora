package com.acciora.order;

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
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@AutoConfigureMockMvc
class OrderLifecycleConcurrencyIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private OrderRepository orders;
	@Autowired private TokenService tokens;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private TransactionTemplate transactions;

	private UUID orderId;
	private UUID buyerId;
	private UUID ownerId;
	private UUID customerId;
	private UUID restaurantId;
	private String customerToken;
	private String restaurantToken;

	@BeforeEach
	void setUp() {
		transactions.executeWithoutResult(tx -> {
			String suffix = UUID.randomUUID().toString();
			User buyer = users.save(new User("race-buyer-" + suffix + "@example.com", "unused", Role.CUSTOMER, true));
			buyerId = buyer.getId();
			Customer customer = customers.save(new Customer(buyer, "Buyer"));
			customerId = customer.getId();
			User owner = users.save(new User("race-owner-" + suffix + "@example.com", "unused", Role.RESTAURANT, true));
			ownerId = owner.getId();
			Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1, 79.1, null));
			restaurantId = restaurant.getId();
			Order order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
			orderId = order.getId();
			jdbc.update("UPDATE orders SET payment_status = 'PAID' WHERE id = ?", orderId);
			customerToken = tokens.issue(buyer, customerId);
			restaurantToken = tokens.issue(owner, restaurantId);
		});
	}

	@AfterEach
	void cleanUp() {
		if (orderId != null) {
			transactions.executeWithoutResult(tx -> {
				jdbc.update("DELETE FROM outbox_events WHERE aggregate_id = ?", orderId);
				jdbc.update("DELETE FROM order_status_history WHERE order_id = ?", orderId);
				jdbc.update("DELETE FROM orders WHERE id = ?", orderId);
				jdbc.update("DELETE FROM restaurants WHERE id = ?", restaurantId);
				jdbc.update("DELETE FROM customers WHERE id = ?", customerId);
				jdbc.update("DELETE FROM users WHERE id IN (?, ?)", buyerId, ownerId);
			});
		}
	}

	@Test
	void shouldSerializeDuplicateAcceptanceWithoutDuplicateEffects() throws Exception {
		assertEquals(List.of(200, 200), race(
				() -> update(restaurantToken, "ACCEPTED"), () -> update(restaurantToken, "ACCEPTED")));
		assertEquals("ACCEPTED", state());
		assertEquals(1, count("order_status_history", "order_id"));
		assertEquals(1, count("outbox_events", "aggregate_id"));
	}

	@Test
	void shouldSerializeAcceptanceAgainstCustomerCancellation() throws Exception {
		var outcomes = race(() -> update(restaurantToken, "ACCEPTED"), () -> update(customerToken, "CANCELLED"));
		assertEquals(List.of(200, 409), outcomes.stream().sorted().toList());
		assertTrue(List.of("ACCEPTED", "CANCELLED").contains(state()));
		assertEquals(1, count("order_status_history", "order_id"));
		assertEquals(1, count("outbox_events", "aggregate_id"));
	}

	@Test
	void shouldRollBackStateHistoryAndOutboxTogether() {
		assertThrows(IllegalStateException.class, () -> transactions.executeWithoutResult(tx -> {
			try {
				assertEquals(200, update(restaurantToken, "ACCEPTED"));
			}
			catch (Exception exception) {
				throw new AssertionError(exception);
			}
			throw new IllegalStateException("Abort the enclosing database transaction after writing the outbox.");
		}));
		assertEquals("PLACED", state());
		assertEquals(0, count("order_status_history", "order_id"));
		assertEquals(0, count("outbox_events", "aggregate_id"));
	}

	@Test
	void shouldReturnControlledFailureWhenOrderLockTimesOut() throws Exception {
		var locked = new CountDownLatch(1);
		var release = new CountDownLatch(1);
		try (var executor = Executors.newSingleThreadExecutor()) {
			var holder = executor.submit(() -> transactions.executeWithoutResult(tx -> {
				jdbc.queryForObject("SELECT id FROM orders WHERE id = ? FOR UPDATE", UUID.class, orderId);
				locked.countDown();
				try {
					assertTrue(release.await(20, TimeUnit.SECONDS));
				}
				catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
					throw new AssertionError(exception);
				}
			}));
			try {
				assertTrue(locked.await(10, TimeUnit.SECONDS));
				assertEquals(503, update(restaurantToken, "ACCEPTED"));
			}
			finally {
				release.countDown();
				holder.get(10, TimeUnit.SECONDS);
			}
		}
		assertEquals("PLACED", state());
		assertEquals(0, count("order_status_history", "order_id"));
		assertEquals(0, count("outbox_events", "aggregate_id"));
	}

	private int update(String token, String status) throws Exception {
		return mvc.perform(post("/api/orders/{id}/status", orderId)
				.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\":\"" + status + "\"}")).andReturn().getResponse().getStatus();
	}

	private List<Integer> race(Callable<Integer> first, Callable<Integer> second) throws Exception {
		try (var executor = Executors.newFixedThreadPool(2)) {
			var ready = new CountDownLatch(2);
			var start = new CountDownLatch(1);
			var futures = List.of(first, second).stream().map(task -> executor.submit(() -> {
				ready.countDown();
				assertTrue(start.await(10, TimeUnit.SECONDS));
				return task.call();
			})).toList();
			try {
				assertTrue(ready.await(10, TimeUnit.SECONDS));
				start.countDown();
				return List.of(futures.getFirst().get(20, TimeUnit.SECONDS),
						futures.getLast().get(20, TimeUnit.SECONDS));
			}
			finally {
				start.countDown();
				executor.shutdownNow();
			}
		}
	}

	private String state() {
		return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
	}

	private int count(String table, String column) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + column + " = ?",
				Integer.class, orderId);
	}
}
