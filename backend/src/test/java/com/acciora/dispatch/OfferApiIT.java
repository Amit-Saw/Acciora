package com.acciora.dispatch;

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
import com.acciora.order.persistence.OrderRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class OfferApiIT extends IntegrationTestSupport {

	private static final String PASSWORD = "A-strong-passw0rd!";

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private RiderRepository riders;
	@Autowired private OrderRepository orders;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderOfferRepository offers;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

	private Rider rider;
	private Rider otherRider;
	private String riderToken;
	private String otherRiderToken;
	private String customerToken;
	private Order order;
	private DispatchJob job;
	private RiderOffer actionable;

	@BeforeEach
	void setUp() throws Exception {
		rider = createRider("offer-rider@example.com", "Offer Rider");
		riderToken = login("offer-rider@example.com");
		otherRider = createRider("offer-other@example.com", "Other Rider");
		otherRiderToken = login("offer-other@example.com");
		User customerUser = users.save(new User("offer-customer@example.com", passwordEncoder().encode(PASSWORD),
				Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(customerUser, "Customer"));
		customerToken = login("offer-customer@example.com");
		User owner = users.save(new User("offer-owner@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1, 79.1, null));
		order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		job = jobs.saveAndFlush(new DispatchJob(order));

		Instant now = Instant.now();
		actionable = offers.saveAndFlush(new RiderOffer(job, rider, 1, 500.0, now, now.plusSeconds(30)));

		Order secondOrder = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.ONE, "INR", 21.3, 79.3,
				null));
		DispatchJob secondJob = jobs.saveAndFlush(new DispatchJob(secondOrder));
		// Still PENDING in storage but already past expiry: must be excluded before cleanup runs.
		offers.saveAndFlush(new RiderOffer(secondJob, rider, 1, 500.0, now.minusSeconds(60), now.minusSeconds(30)));
	}

	@Test
	void shouldReturnOnlyActionableOffers() throws Exception {
		mvc.perform(get("/api/riders/{id}/offers", rider.getId()).header("Authorization", "Bearer " + riderToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.offers.length()").value(1))
				.andExpect(jsonPath("$.offers[0].offer_id").value(actionable.getId().toString()))
				.andExpect(jsonPath("$.offers[0].order_id").value(order.getId().toString()))
				.andExpect(jsonPath("$.offers[0].restaurant_id").value(order.getRestaurant().getId().toString()))
				.andExpect(jsonPath("$.offers[0].pickup.lat").value(21.1));
	}

	@Test
	void shouldReturnEmptyCollectionWithoutOffers() throws Exception {
		mvc.perform(get("/api/riders/{id}/offers", otherRider.getId())
						.header("Authorization", "Bearer " + otherRiderToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.offers.length()").value(0));
	}

	@Test
	void shouldConcealOtherRidersOffers() throws Exception {
		mvc.perform(get("/api/riders/{id}/offers", rider.getId())
						.header("Authorization", "Bearer " + otherRiderToken))
				.andExpect(status().isNotFound());
	}

	@Test
	void shouldRejectNonRiderRoles() throws Exception {
		mvc.perform(get("/api/riders/{id}/offers", rider.getId())
						.header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isForbidden());
	}

	@Test
	void shouldRequireAuthentication() throws Exception {
		mvc.perform(get("/api/riders/{id}/offers", rider.getId())).andExpect(status().isUnauthorized());
	}

	private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder() {
		return passwordEncoder;
	}

	private Rider createRider(String email, String name) {
		User user = users.save(new User(email, passwordEncoder.encode(PASSWORD), Role.RIDER, true));
		return riders.save(new Rider(user, name, 2));
	}

	private String login(String email) throws Exception {
		String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}
								""".formatted(email, PASSWORD)))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.access_token");
	}
}
