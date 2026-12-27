package com.acciora.order;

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
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class OrderRetrievalIT extends IntegrationTestSupport {

	private static final String PASSWORD = "A-strong-passw0rd!";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private CustomerRepository customerRepository;

	@Autowired
	private RestaurantRepository restaurantRepository;

	@Autowired
	private RiderRepository riderRepository;

	@Autowired
	private OrderRepository orderRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private String customerAToken;

	private String customerBToken;

	private String restaurantAToken;

	private String riderToken;

	private String adminToken;

	private Order orderA;

	private Order orderB;

	@BeforeEach
	void setUp() throws Exception {
		customerAToken = registerAndLoginCustomer("order-a@example.com");
		customerBToken = registerAndLoginCustomer("order-b@example.com");
		Customer customerA = customerFor("order-a@example.com");
		Customer customerB = customerFor("order-b@example.com");

		Restaurant restaurantA = createRestaurant("rest-a@example.com", "Restaurant A");
		Restaurant restaurantB = createRestaurant("rest-b@example.com", "Restaurant B");
		restaurantAToken = login("rest-a@example.com");

		User riderUser = userRepository.save(new User("rider-a@example.com", passwordEncoder.encode(PASSWORD),
				Role.RIDER, true));
		riderRepository.save(new Rider(riderUser, "Rider A", 2));
		riderToken = login("rider-a@example.com");

		userRepository.save(new User("admin-a@example.com", passwordEncoder.encode(PASSWORD), Role.ADMIN, true));
		adminToken = login("admin-a@example.com");

		orderA = orderRepository.saveAndFlush(
				new Order(customerA, restaurantA, new BigDecimal("450.00"), "INR", 21.1502, 79.0921, "Address A"));
		orderB = orderRepository.saveAndFlush(
				new Order(customerB, restaurantB, new BigDecimal("250.00"), "INR", 21.1602, 79.1021, "Address B"));
	}

	@Test
	void shouldReturnOwnOrderToCustomerWithMandatoryFields() throws Exception {
		mockMvc.perform(get("/api/orders/{id}", orderA.getId()).header("Authorization", "Bearer " + customerAToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(orderA.getId().toString()))
				.andExpect(jsonPath("$.status").value("PLACED"))
				.andExpect(jsonPath("$.total").value(450.00));
	}

	@Test
	void shouldConcealOtherCustomersOrder() throws Exception {
		mockMvc.perform(get("/api/orders/{id}", orderB.getId()).header("Authorization", "Bearer " + customerAToken))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
	}

	@Test
	void shouldAllowAssociatedRestaurantAndRejectUnrelatedRestaurant() throws Exception {
		mockMvc.perform(get("/api/orders/{id}", orderA.getId())
						.header("Authorization", "Bearer " + restaurantAToken))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/orders/{id}", orderB.getId())
						.header("Authorization", "Bearer " + restaurantAToken))
				.andExpect(status().isNotFound());
	}

	@Test
	void shouldConcealOrderFromUnassignedRider() throws Exception {
		mockMvc.perform(get("/api/orders/{id}", orderA.getId()).header("Authorization", "Bearer " + riderToken))
				.andExpect(status().isNotFound());
	}

	@Test
	void shouldAllowAdminOperationalAccess() throws Exception {
		mockMvc.perform(get("/api/orders/{id}", orderA.getId()).header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/orders/{id}", orderB.getId()).header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk());
	}

	@Test
	void shouldRequireAuthenticationForRetrieval() throws Exception {
		mockMvc.perform(get("/api/orders/{id}", orderA.getId())).andExpect(status().isUnauthorized());
	}

	@Test
	void shouldListOnlyOrdersVisibleToTheActor() throws Exception {
		mockMvc.perform(get("/api/orders").header("Authorization", "Bearer " + customerAToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.orders.length()").value(1))
				.andExpect(jsonPath("$.orders[0].id").value(orderA.getId().toString()))
				.andExpect(jsonPath("$.total_elements").value(1));

		mockMvc.perform(get("/api/orders").header("Authorization", "Bearer " + restaurantAToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.orders.length()").value(1))
				.andExpect(jsonPath("$.orders[0].id").value(orderA.getId().toString()));

		mockMvc.perform(get("/api/orders").header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.orders[*].id",
						org.hamcrest.Matchers.hasItems(orderA.getId().toString(), orderB.getId().toString())))
				.andExpect(jsonPath("$.size").value(20));
	}

	@Test
	void shouldReturnEmptyCollectionForRiderWithoutAssignments() throws Exception {
		mockMvc.perform(get("/api/orders").header("Authorization", "Bearer " + riderToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.orders.length()").value(0));
	}

	@Test
	void shouldSortVisibleOrdersByCreationTimeAndPreserveDefault() throws Exception {
		Order later = orderRepository.saveAndFlush(new Order(orderA.getCustomer(), orderA.getRestaurant(),
				new BigDecimal("125.00"), "INR", 21.1502, 79.0921, "Later address"));
		assertTrue(orderA.getCreatedAt().isBefore(later.getCreatedAt()),
				"Test orders must have distinct creation times");
		for (String sort : new String[] { null, "created_at,asc", "created_at,desc" }) {
			var request = get("/api/orders").header("Authorization", "Bearer " + customerAToken);
			if (sort != null) {
				request.param("sort", sort);
			}
			String body = mockMvc.perform(request).andExpect(status().isOk())
					.andReturn().getResponse().getContentAsString();
			java.util.List<String> ids = JsonPath.read(body, "$.orders[*].id");
			assertTrue(ids.size() == 2 && !ids.contains(orderB.getId().toString()),
					"Sorting must not expose another customer's order");
			assertTrue("created_at,asc".equals(sort)
							? ids.equals(java.util.List.of(orderA.getId().toString(), later.getId().toString()))
							: ids.equals(java.util.List.of(later.getId().toString(), orderA.getId().toString())),
					"Unexpected order for sort=" + sort);
		}
	}

	@Test
	void shouldRejectUnsupportedSortFieldsAndDirections() throws Exception {
		for (String sort : new String[] { "total,asc", "created_at,up", "createdAt,asc" }) {
			mockMvc.perform(get("/api/orders").param("sort", sort)
							.header("Authorization", "Bearer " + adminToken))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		}
	}

	@Test
	void shouldDocumentOrderSortInGeneratedOpenApi() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.paths['/api/orders'].get.parameters[?(@.name == 'sort')].name",
						org.hamcrest.Matchers.hasItem("sort")));
	}

	@Test
	void shouldFilterByStatusAndBoundPageSize() throws Exception {
		mockMvc.perform(get("/api/orders")
						.param("status", "PLACED")
						.header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.orders[*].status", org.hamcrest.Matchers.everyItem(
						org.hamcrest.Matchers.is("PLACED"))));

		mockMvc.perform(get("/api/orders")
						.param("status", "DELIVERED")
						.header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.orders[*].status", org.hamcrest.Matchers.everyItem(
						org.hamcrest.Matchers.is("DELIVERED"))));

		mockMvc.perform(get("/api/orders")
						.param("size", "101")
						.header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isBadRequest());
	}

	private Customer customerFor(String email) {
		User user = userRepository.findByEmail(email).orElseThrow();
		return customerRepository.findByUserId(user.getId()).orElseThrow();
	}

	private Restaurant createRestaurant(String email, String name) {
		User user = userRepository.save(new User(email, passwordEncoder.encode(PASSWORD), Role.RESTAURANT, true));
		return restaurantRepository.save(new Restaurant(user, name, 21.1458, 79.0882, "Address"));
	}

	private String registerAndLoginCustomer(String email) throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s","display_name":"Demo Customer"}
								""".formatted(email, PASSWORD)))
				.andExpect(status().isCreated());

		return login(email);
	}

	private String login(String email) throws Exception {
		String body = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}
								""".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		return JsonPath.read(body, "$.access_token");
	}

}
