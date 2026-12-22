package com.acciora.support;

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
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@AutoConfigureMockMvc
@Transactional
abstract class SupportTestSupport extends IntegrationTestSupport {

	@Autowired protected MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private OrderRepository orders;
	@Autowired private TokenService tokens;

	protected UUID orderId;
	protected String customerToken;
	protected String otherCustomerToken;

	@BeforeEach
	void createSupportFixtures() {
		User buyer = users.save(new User("ask-buyer" + UUID.randomUUID() + "@example.com", "unused", Role.CUSTOMER,
				true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User otherBuyer = users.save(new User("ask-other" + UUID.randomUUID() + "@example.com", "unused",
				Role.CUSTOMER, true));
		Customer otherCustomer = customers.save(new Customer(otherBuyer, "Other"));
		User owner = users.save(new User("ask-owner" + UUID.randomUUID() + "@example.com", "unused",
				Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
		orderId = orders.saveAndFlush(new Order(customer, restaurant, new BigDecimal("99.50"), "INR", 21.2,
				79.2, null)).getId();
		customerToken = tokens.issue(buyer, customer.getId());
		otherCustomerToken = tokens.issue(otherBuyer, otherCustomer.getId());
	}

	protected ResultActions ask(String token, String body) throws Exception {
		return mvc.perform(post("/api/support/ask").header("Authorization", "Bearer " + token)
				.contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body));
	}
}
