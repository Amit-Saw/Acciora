package com.acciora.order;

import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.domain.AssignmentStatus;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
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
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class OrderLifecycleRiderIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private RiderRepository riders;
	@Autowired private OrderRepository orders;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderOfferRepository offers;
	@Autowired private RiderAssignmentRepository assignments;
	@Autowired private TokenService tokens;
	@Autowired private JdbcTemplate jdbc;

	private Customer customer;
	private Restaurant restaurant;
	private Rider rider;
	private Rider otherRider;
	private Order order;
	private String riderToken;
	private String otherRiderToken;
	private String customerToken;
	private String restaurantToken;

	@BeforeEach
	void setUp() {
		User buyer = users.save(new User("ride-buyer@example.com", "unused", Role.CUSTOMER, true));
		customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("ride-owner@example.com", "unused", Role.RESTAURANT, true));
		restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
		User riderUser = users.save(new User("ride-rider@example.com", "unused", Role.RIDER, true));
		rider = riders.saveAndFlush(new Rider(riderUser, "Rider", 2));
		rider.updateAvailability(true);
		rider = riders.saveAndFlush(rider);
		User otherUser = users.save(new User("ride-other@example.com", "unused", Role.RIDER, true));
		otherRider = riders.saveAndFlush(new Rider(otherUser, "Other", 2));

		order = createOrder(OrderStatus.READY);
		assignRider(order, rider);

		riderToken = tokens.issue(riderUser, rider.getId());
		otherRiderToken = tokens.issue(otherUser, otherRider.getId());
		customerToken = tokens.issue(buyer, customer.getId());
		restaurantToken = tokens.issue(owner, restaurant.getId());
	}

	@Test
	void shouldAllowAssignedRiderToCompletePickupAndDelivery() throws Exception {
		update(riderToken, "PICKED_UP").andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PICKED_UP"));
		update(riderToken, "DELIVERED").andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DELIVERED"));

		Order delivered = orders.findById(order.getId()).orElseThrow();
		assertEquals(OrderStatus.DELIVERED, delivered.getStatus());
		assertNotNull(delivered.getPickedUpAt());
		assertNotNull(delivered.getDeliveredAt());
		assertTrue(assignments.findByOrderIdAndStatus(order.getId(), AssignmentStatus.ACTIVE).isEmpty());
		assertEquals(0, riders.findById(rider.getId()).orElseThrow().getActiveAssignments());
		assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?",
				Integer.class, order.getId()));
	}

	@Test
	void shouldConcealRiderTransitionFromUnassignedRider() throws Exception {
		update(otherRiderToken, "PICKED_UP").andExpect(status().isNotFound());
		assertEquals(OrderStatus.READY, orders.findById(order.getId()).orElseThrow().getStatus());
	}

	@Test
	void shouldRejectCustomerRiderTransition() throws Exception {
		update(customerToken, "PICKED_UP").andExpect(status().isForbidden());
	}

	@Test
	void shouldNotReleaseCapacityTwiceOnRepeatedDelivery() throws Exception {
		update(riderToken, "PICKED_UP").andExpect(status().isOk());
		update(riderToken, "DELIVERED").andExpect(status().isOk());
		// The assignment is terminated, so the rider no longer owns the order.
		update(riderToken, "DELIVERED").andExpect(status().isNotFound());

		assertEquals(0, riders.findById(rider.getId()).orElseThrow().getActiveAssignments());
		assertEquals(1, assignments.count());
	}

	@Test
	void shouldReleaseCapacityOnEligibleCancellation() throws Exception {
		Order second = createOrder(OrderStatus.ACCEPTED);
		assignRider(second, rider);
		assertEquals(2, riders.findById(rider.getId()).orElseThrow().getActiveAssignments());

		mvc.perform(post("/api/orders/{id}/status", second.getId())
						.header("Authorization", "Bearer " + restaurantToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"status\":\"CANCELLED\",\"reason\":\"Restaurant closed\"}"))
				.andExpect(status().isOk());

		assertEquals(1, riders.findById(rider.getId()).orElseThrow().getActiveAssignments());
		assertTrue(assignments.findByOrderIdAndStatus(second.getId(), AssignmentStatus.ACTIVE).isEmpty());
		var cancelled = assignments.findAll().stream()
				.filter(a -> a.getOrder().getId().equals(second.getId())).findFirst().orElseThrow();
		assertEquals(AssignmentStatus.CANCELLED, cancelled.getStatus());
		assertNotNull(cancelled.getEndedAt());
		assertEquals("ORDER_CANCELLED", cancelled.getTerminationReason());
	}

	private ResultActions update(String token, String target) throws Exception {
		return mvc.perform(post("/api/orders/{id}/status", order.getId())
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\":\"" + target + "\"}"));
	}

	private Order createOrder(OrderStatus target) {
		Order created = orders.saveAndFlush(
				new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		created.confirmPayment(Instant.now());
		created.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
		if (target == OrderStatus.READY) {
			created.transitionTo(OrderStatus.READY, Role.RESTAURANT, Instant.now(), null);
		}
		return orders.saveAndFlush(created);
	}

	private void assignRider(Order targetOrder, Rider assignedRider) {
		DispatchJob job = jobs.saveAndFlush(new DispatchJob(targetOrder));
		jdbc.update("UPDATE dispatch_jobs SET status = 'ASSIGNED' WHERE id = ?", job.getId());
		Instant now = Instant.now();
		RiderOffer offer = offers.saveAndFlush(new RiderOffer(job, assignedRider, 1, 100.0, now,
				now.plusSeconds(30)));
		assignments.saveAndFlush(new RiderAssignment(targetOrder, assignedRider, offer, now));
		assignedRider.consumeCapacity();
		riders.saveAndFlush(assignedRider);
	}
}
