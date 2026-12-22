package com.acciora.dispatch;

import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.order.domain.Order;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class RiderAssignmentApiIT extends IntegrationTestSupport {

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

	private Rider rider;
	private Rider otherRider;
	private String riderToken;
	private String otherRiderToken;
	private String adminToken;
	private RiderAssignment assignment;

	@BeforeEach
	void setUp() {
		User buyer = users.save(new User("asg-buyer@example.com", "unused", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("asg-owner@example.com", "unused", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
		User riderUser = users.save(new User("asg-rider@example.com", "unused", Role.RIDER, true));
		rider = riders.saveAndFlush(new Rider(riderUser, "Rider", 2));
		User otherUser = users.save(new User("asg-other@example.com", "unused", Role.RIDER, true));
		otherRider = riders.saveAndFlush(new Rider(otherUser, "Other", 2));
		User admin = users.save(new User("asg-admin@example.com", "unused", Role.ADMIN, true));

		Order order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2,
				null));
		DispatchJob job = jobs.saveAndFlush(new DispatchJob(order));
		Instant now = Instant.now();
		RiderOffer offer = offers.saveAndFlush(new RiderOffer(job, rider, 1, 100.0, now, now.plusSeconds(30)));
		assignment = assignments.saveAndFlush(new RiderAssignment(order, rider, offer, now));

		riderToken = tokens.issue(riderUser, rider.getId());
		otherRiderToken = tokens.issue(otherUser, otherRider.getId());
		adminToken = tokens.issue(admin, admin.getId());
	}

	@Test
	void shouldListOwnAssignmentsWithMandatoryFields() throws Exception {
		mvc.perform(get("/api/riders/{id}/assignments", rider.getId())
						.header("Authorization", "Bearer " + riderToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.assignments.length()").value(1))
				.andExpect(jsonPath("$.assignments[0].id").value(assignment.getId().toString()))
				.andExpect(jsonPath("$.assignments[0].order_id").isNotEmpty())
				.andExpect(jsonPath("$.assignments[0].status").value("ACTIVE"))
				.andExpect(jsonPath("$.assignments[0].order_status").value("PLACED"))
				.andExpect(jsonPath("$.assignments[0].pickup.lat").value(21.1458))
				.andExpect(jsonPath("$.assignments[0].delivery.lat").value(21.2))
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(20));
	}

	@Test
	void shouldConcealAssignmentsFromOtherRiders() throws Exception {
		mvc.perform(get("/api/riders/{id}/assignments", rider.getId())
						.header("Authorization", "Bearer " + otherRiderToken))
				.andExpect(status().isNotFound());
	}

	@Test
	void shouldAllowAdminOperationalAccess() throws Exception {
		mvc.perform(get("/api/riders/{id}/assignments", rider.getId())
						.header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk());
	}

	@Test
	void shouldBoundPageSize() throws Exception {
		mvc.perform(get("/api/riders/{id}/assignments", rider.getId())
						.param("size", "101")
						.header("Authorization", "Bearer " + riderToken))
				.andExpect(status().isBadRequest());
	}
}
