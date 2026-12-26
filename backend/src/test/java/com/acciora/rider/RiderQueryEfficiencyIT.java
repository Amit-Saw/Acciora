package com.acciora.rider;

import com.acciora.auth.application.TokenService;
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
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Guards the hot rider read paths against lazy-loading round trips. Every
 * statement is a network round trip to the managed database, so the count is
 * part of the deployed latency budget.
 */
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class RiderQueryEfficiencyIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private RiderRepository riders;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private OrderRepository orders;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderOfferRepository offers;
	@Autowired private TokenService tokens;
	@Autowired private EntityManager entityManager;
	@Autowired private EntityManagerFactory entityManagerFactory;

	private User riderUser;
	private Rider rider;
	private String token;

	@BeforeEach
	void setUp() {
		riderUser = users.save(new User("query-rider@example.com", "unused", Role.RIDER, true));
		rider = riders.saveAndFlush(new Rider(riderUser, "Rider", 2));
		User owner = users.save(new User("query-owner@example.com", "unused", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
		User buyer = users.save(new User("query-buyer@example.com", "unused", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		Order order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		DispatchJob job = jobs.saveAndFlush(new DispatchJob(order));
		Instant now = Instant.now();
		offers.saveAndFlush(new RiderOffer(job, rider, 1, 100.0, now, now.plusSeconds(60)));
		token = tokens.issue(riderUser, rider.getId());
		entityManager.flush();
		entityManager.clear();
	}

	@Test
	void shouldReadRiderProfileWithinOneStatement() throws Exception {
		Statistics statistics = statistics();
		statistics.clear();

		mvc.perform(get("/api/riders/{id}", rider.getId()).header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());

		assertTrue(statistics.getPrepareStatementCount() <= 1,
				"profile statements=" + statistics.getPrepareStatementCount());
	}

	@Test
	void shouldReadActionableOffersWithinOneStatement() throws Exception {
		Statistics statistics = statistics();
		statistics.clear();

		mvc.perform(get("/api/riders/{id}/offers", rider.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());

		assertTrue(statistics.getPrepareStatementCount() <= 1,
				"offer statements=" + statistics.getPrepareStatementCount());
	}

	@Test
	void shouldAuthorizeHeartbeatWithOneDatabaseStatement() throws Exception {
		Statistics statistics = statistics();
		statistics.clear();

		mvc.perform(post("/api/riders/{id}/location", rider.getId())
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"lat\":21.1458,\"lng\":79.0882}"))
				.andExpect(status().isOk());

		assertEquals(1, statistics.getPrepareStatementCount(),
				"heartbeat statements=" + statistics.getPrepareStatementCount());
	}

	private Statistics statistics() {
		return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
	}
}
