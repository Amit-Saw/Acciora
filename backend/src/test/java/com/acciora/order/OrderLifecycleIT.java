package com.acciora.order;

import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.order.persistence.OrderStatusHistoryRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
@Transactional
class OrderLifecycleIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private OrderRepository orders;
	@Autowired private OrderStatusHistoryRepository history;
	@Autowired private TokenService tokens;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private EntityManager entityManager;
	@Autowired private RiderRepository riders;

	private Order order;
	private String customerToken;
	private String restaurantToken;
	private String strangerToken;
	private String adminToken;
	private User owner;

	@BeforeEach
	void setUp() {
		User buyer = users.save(new User("lifecycle-buyer@example.com", "unused", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		owner = users.save(new User("lifecycle-kitchen@example.com", "unused", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1, 79.1, null));
		User stranger = users.save(new User("lifecycle-stranger@example.com", "unused", Role.CUSTOMER, true));
		Customer otherCustomer = customers.save(new Customer(stranger, "Stranger"));
		User admin = users.save(new User("lifecycle-admin@example.com", "unused", Role.ADMIN, true));
		order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		customerToken = tokens.issue(buyer, customer.getId());
		restaurantToken = tokens.issue(owner, restaurant.getId());
		strangerToken = tokens.issue(stranger, otherCustomer.getId());
		adminToken = tokens.issue(admin, admin.getId());
	}

	@Test
	void shouldRejectUnpaidAcceptanceWithoutEffects() throws Exception {
		update(restaurantToken, "ACCEPTED").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("PAYMENT_REQUIRED"));
		assertEquals(OrderStatus.PLACED, orders.findById(order.getId()).orElseThrow().getStatus());
		assertTrue(history.findAllByOrderIdOrderByOccurredAtAsc(order.getId()).isEmpty());
	}

	@Test
	void shouldAcceptPaidOrderAndReadyItWithDurableEvents() throws Exception {
		markPaid();
		update(restaurantToken, "ACCEPTED").andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACCEPTED"))
				.andExpect(jsonPath("$.accepted_at").isNotEmpty());
		update(restaurantToken, "READY").andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("READY"))
				.andExpect(jsonPath("$.ready_at").isNotEmpty());
		assertEquals(2, history.findAllByOrderIdOrderByOccurredAtAsc(order.getId()).size());
		assertEquals(2, eventCount());
		assertNotNull(order.getAcceptedAt());
		assertNotNull(order.getReadyAt());
		var accepted = history.findAllByOrderIdOrderByOccurredAtAsc(order.getId()).getFirst();
		assertEquals(owner.getId(), accepted.getActorUserId());
	}

	@Test
	void shouldReplayAuthorizedStatusWithoutDuplicateHistoryOrEvents() throws Exception {
		markPaid();
		update(restaurantToken, "ACCEPTED").andExpect(status().isOk());
		var acceptedAt = order.getAcceptedAt();
		update(restaurantToken, "ACCEPTED").andExpect(status().isOk());
		assertEquals(acceptedAt, order.getAcceptedAt());
		assertEquals(1, history.findAllByOrderIdOrderByOccurredAtAsc(order.getId()).size());
		assertEquals(1, eventCount());
		update(customerToken, "ACCEPTED").andExpect(status().isForbidden());
	}

	@Test
	void shouldCancelPlacedOrderOnceAndProtectTerminalState() throws Exception {
		update(customerToken, "CANCELLED").andExpect(status().isOk());
		update(customerToken, "CANCELLED").andExpect(status().isOk());
		update(restaurantToken, "ACCEPTED").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_ORDER_TRANSITION"));
		assertNotNull(order.getCancelledAt());
		assertEquals(1, history.findAllByOrderIdOrderByOccurredAtAsc(order.getId()).size());
		assertEquals(1, eventCount());
	}

	@Test
	void shouldRestrictCancellationAfterAcceptanceAndReadiness() throws Exception {
		markPaid();
		update(restaurantToken, "ACCEPTED").andExpect(status().isOk());
		update(customerToken, "CANCELLED").andExpect(status().isConflict());
		update(restaurantToken, "READY").andExpect(status().isOk());
		update(restaurantToken, "CANCELLED").andExpect(status().isConflict());
	}

	@Test
	void shouldPermitRestaurantCancellationOfAcceptedOrder() throws Exception {
		markPaid();
		update(restaurantToken, "ACCEPTED").andExpect(status().isOk());
		update(restaurantToken, "CANCELLED").andExpect(status().isOk());
		assertEquals(OrderStatus.CANCELLED, order.getStatus());
		update(customerToken, "CANCELLED").andExpect(status().isForbidden());
	}

	@Test
	void shouldRejectSkippedTransitionsAndAdminOverride() throws Exception {
		update(restaurantToken, "READY").andExpect(status().isConflict());
		update(customerToken, "DELIVERED").andExpect(status().isForbidden());
		update(adminToken, "CANCELLED").andExpect(status().isForbidden());
		assertTrue(history.findAllByOrderIdOrderByOccurredAtAsc(order.getId()).isEmpty());
	}

	@Test
	void shouldConcealUnownedOrdersAndRequireAuthentication() throws Exception {
		update(strangerToken, "CANCELLED").andExpect(status().isNotFound());
		mvc.perform(post("/api/orders/{id}/status", order.getId())
				.contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELLED\"}"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void shouldValidateTargetAndReason() throws Exception {
		for (String body : new String[] {"{}", "{\"status\":\"UNKNOWN\"}",
				"{\"status\":\"CANCELLED\",\"reason\":\"" + "x".repeat(501) + "\"}"}) {
			mvc.perform(post("/api/orders/{id}/status", order.getId())
					.header("Authorization", "Bearer " + customerToken)
					.contentType(MediaType.APPLICATION_JSON).content(body))
					.andExpect(status().isBadRequest());
		}
	}

	@Test
	void shouldConcealOrderFromUnrelatedRestaurantAndUnassignedRider() throws Exception {
		User otherOwner = users.save(new User("other-owner@example.com", "unused", Role.RESTAURANT, true));
		Restaurant otherRestaurant = restaurants.save(new Restaurant(otherOwner, "Other", 21, 79, null));
		update(tokens.issue(otherOwner, otherRestaurant.getId()), "ACCEPTED").andExpect(status().isNotFound());
		User riderUser = users.save(new User("lifecycle-rider@example.com", "unused", Role.RIDER, true));
		Rider rider = riders.save(new Rider(riderUser, "Rider", 2));
		update(tokens.issue(riderUser, rider.getId()), "PICKED_UP").andExpect(status().isNotFound());
	}

	@Test
	void shouldRejectReplayWithoutAnAuthorizedSourceTransition() throws Exception {
		jdbc.update("UPDATE orders SET status = 'ACCEPTED' WHERE id = ?", order.getId());
		entityManager.refresh(order);
		update(restaurantToken, "ACCEPTED").andExpect(status().isForbidden());
	}

	@Test
	void shouldConcealMissingOrder() throws Exception {
		mvc.perform(post("/api/orders/{id}/status", java.util.UUID.randomUUID())
				.header("Authorization", "Bearer " + restaurantToken)
				.contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACCEPTED\"}"))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
	}

	private ResultActions update(String token, String target) throws Exception {
		return mvc.perform(post("/api/orders/{id}/status", order.getId())
				.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\":\"" + target + "\"}"));
	}

	private void markPaid() {
		// Isolated persistence fixture; the signed payment workflow is implemented in ACC-012/013.
		jdbc.update("UPDATE orders SET payment_status = 'PAID' WHERE id = ?", order.getId());
		entityManager.refresh(order);
	}

	private int eventCount() {
		return jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?",
				Integer.class, order.getId());
	}
}
