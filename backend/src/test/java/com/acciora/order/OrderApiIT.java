package com.acciora.order;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.order.persistence.OrderStatusHistoryRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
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

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class OrderApiIT extends IntegrationTestSupport {

	private static final String PASSWORD = "A-strong-passw0rd!";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RestaurantRepository restaurantRepository;

	@Autowired
	private OrderRepository orderRepository;

	@Autowired
	private OrderStatusHistoryRepository historyRepository;

	@Autowired
	private CustomerRepository customerRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Restaurant restaurant;

	private String customerToken;

	private UUID customerId;

	@BeforeEach
	void setUp() throws Exception {
		customerToken = registerAndLogin("order-customer@example.com");
		customerId = customerRepository
				.findByUserId(userRepository.findByEmail("order-customer@example.com").orElseThrow().getId())
				.orElseThrow().getId();
		User restaurantUser = userRepository.save(new User("order-kitchen@example.com", "hash", Role.RESTAURANT, true));
		restaurant = restaurantRepository.save(new Restaurant(restaurantUser, "Order Kitchen", 21.1458, 79.0882,
				"Kitchen Address"));
	}

	@Test
	void shouldCreateOrderInPlacedStateWithInitialHistory() throws Exception {
		mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + customerToken)
						.header("Idempotency-Key", "key-create")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPayload("450.00")))
				.andExpect(status().isCreated())
				.andExpect(header().exists("Location"))
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.status").value("PLACED"))
				.andExpect(jsonPath("$.payment_status").value("PENDING"))
				.andExpect(jsonPath("$.total").value(450.00))
				.andExpect(jsonPath("$.currency").value("INR"))
				.andExpect(jsonPath("$.pickup.lat").value(21.1458))
				.andExpect(jsonPath("$.delivery.lat").value(21.1502));

		assertEquals(1, orderRepository.countByCustomerId(customerId));
		Order order = orderRepository.findAll().stream()
				.filter(candidate -> candidate.getCustomer().getId().equals(customerId))
				.findFirst().orElseThrow();
		var history = historyRepository.findAllByOrderIdOrderByOccurredAtAsc(order.getId());
		assertEquals(1, history.size());
		assertEquals(OrderStatus.PLACED, history.get(0).getNewStatus());
		assertNull(history.get(0).getPreviousStatus());
	}

	@Test
	void shouldReplayEquivalentRequestWithSameKey() throws Exception {
		String firstId = createOrder("key-replay", validPayload("450.00"));

		String replayBody = mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + customerToken)
						.header("Idempotency-Key", "key-replay")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPayload("450.0")))
				.andExpect(status().isCreated())
				.andExpect(header().string("Idempotency-Replayed", "true"))
				.andReturn().getResponse().getContentAsString();

		assertEquals(firstId, JsonPath.read(replayBody, "$.id"));
		assertEquals(1, orderRepository.countByCustomerId(customerId));
	}

	@Test
	void shouldRejectConflictingPayloadForSameKey() throws Exception {
		createOrder("key-conflict", validPayload("450.00"));

		mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + customerToken)
						.header("Idempotency-Key", "key-conflict")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPayload("500.00")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));

		assertEquals(1, orderRepository.countByCustomerId(customerId));
	}

	@Test
	void shouldKeepIndependentKeyScopesPerCustomer() throws Exception {
		String firstId = createOrder("shared-key", validPayload("100.00"));
		String otherToken = registerAndLogin("other-customer@example.com");

		String otherBody = mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + otherToken)
						.header("Idempotency-Key", "shared-key")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPayload("100.00")))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();

		assertNotEquals(firstId, JsonPath.read(otherBody, "$.id"));
		assertEquals(1, orderRepository.countByCustomerId(customerId));
	}

	@Test
	void shouldRejectMissingIdempotencyKey() throws Exception {
		mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + customerToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPayload("100.00")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + customerToken)
						.header("Idempotency-Key", "   ")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPayload("100.00")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void shouldCreateOrderWithoutOptionalDeliveryAddress() throws Exception {
		mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + customerToken)
						.header("Idempotency-Key", "key-no-address")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"restaurant_id":"%s","total":75.00,"delivery_lat":21.1502,"delivery_lng":79.0921}
								""".formatted(restaurant.getId())))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.delivery.address").isEmpty());
	}

	@Test
	void shouldRejectInvalidOrderPayload() throws Exception {
		mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + customerToken)
						.header("Idempotency-Key", "key-invalid-total")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPayload("-10.00")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + customerToken)
						.header("Idempotency-Key", "key-invalid-lat")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"restaurant_id":"%s","total":10.00,"delivery_lat":91,"delivery_lng":79.0}
								""".formatted(restaurant.getId())))
				.andExpect(status().isBadRequest());
	}

	@Test
	void shouldRejectUnknownRestaurant() throws Exception {
		mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + customerToken)
						.header("Idempotency-Key", "key-unknown-restaurant")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"restaurant_id":"00000000-0000-0000-0000-000000000000","total":10.00,"delivery_lat":21.1,"delivery_lng":79.0}
								"""))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESTAURANT_NOT_FOUND"));
	}

	@Test
	void shouldRejectRestaurantActorCreatingOrder() throws Exception {
		User restaurantUser = userRepository
				.save(new User("actor-rest@example.com", passwordEncoder.encode(PASSWORD), Role.RESTAURANT, true));
		restaurantRepository.save(new Restaurant(restaurantUser, "Actor Kitchen", 21.15, 79.09, null));
		String restaurantToken = login("actor-rest@example.com");

		mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + restaurantToken)
						.header("Idempotency-Key", "key-wrong-role")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPayload("100.00")))
				.andExpect(status().isForbidden());
	}

	private String validPayload(String total) {
		return """
				{"restaurant_id":"%s","total":%s,"delivery_lat":21.1502,"delivery_lng":79.0921,"delivery_address":"Demo Customer Address"}
				""".formatted(restaurant.getId(), total);
	}

	private String createOrder(String key, String payload) throws Exception {
		String body = mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + customerToken)
						.header("Idempotency-Key", key)
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();

		return JsonPath.read(body, "$.id");
	}

	private String registerAndLogin(String email) throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s","display_name":"Demo User"}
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
