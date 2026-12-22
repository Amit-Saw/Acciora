package com.acciora.order;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@AutoConfigureMockMvc
class OrderCreationConcurrencyIT extends IntegrationTestSupport {

	private static final String PASSWORD = "A-strong-passw0rd!";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RestaurantRepository restaurantRepository;

	@Autowired
	private OrderRepository orderRepository;

	private Restaurant restaurant;

	private String customerToken;

	private UUID customerId;

	@BeforeEach
	void setUp() throws Exception {
		String suffix = UUID.randomUUID().toString();
		RegisterResult actor = registerAndLogin("conc-customer-" + suffix + "@example.com");
		customerToken = actor.token();
		customerId = actor.actorId();

		User restaurantUser = userRepository
				.save(new User("conc-kitchen-" + suffix + "@example.com", "hash", Role.RESTAURANT, true));
		restaurant = restaurantRepository.save(new Restaurant(restaurantUser, "Concurrency Kitchen", 21.1458,
				79.0882, null));
	}

	@Test
	void shouldCreateExactlyOneOrderForConcurrentEquivalentRequests() throws Exception {
		String key = "conc-key-" + UUID.randomUUID();
		String payload = payload("250.00");

		List<MvcResult> results = runConcurrently(
				() -> performOrder(key, payload),
				() -> performOrder(key, payload));

		assertEquals(List.of(201, 201), statuses(results));
		assertEquals(1, orderIds(results).size());
		assertEquals(1, orderRepository.countByCustomerId(customerId));
	}

	@Test
	void shouldAllowOnlyOneOrderForConcurrentConflictingRequests() throws Exception {
		String key = "conc-conflict-" + UUID.randomUUID();

		List<MvcResult> results = runConcurrently(
				() -> performOrder(key, payload("250.00")),
				() -> performOrder(key, payload("300.00")));

		assertEquals(List.of(201, 409), statuses(results).stream().sorted().toList());
		assertEquals(1, orderRepository.countByCustomerId(customerId));
	}

	private MvcResult performOrder(String key, String payload) throws Exception {
		return mockMvc.perform(post("/api/orders")
						.header("Authorization", "Bearer " + customerToken)
						.header("Idempotency-Key", key)
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andReturn();
	}

	private List<Integer> statuses(List<MvcResult> results) {
		return results.stream().map(result -> result.getResponse().getStatus()).toList();
	}

	private Set<String> orderIds(List<MvcResult> results) throws Exception {
		Set<String> ids = new HashSet<>();
		for (MvcResult result : results) {
			ids.add(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
		}
		return ids;
	}

	@SafeVarargs
	private final List<MvcResult> runConcurrently(Callable<MvcResult>... tasks) throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(tasks.length);
		CountDownLatch start = new CountDownLatch(1);
		try {
			List<Future<MvcResult>> futures = new ArrayList<>();
			for (Callable<MvcResult> task : tasks) {
				futures.add(executor.submit(() -> {
					start.await();
					return task.call();
				}));
			}
			start.countDown();

			List<MvcResult> results = new ArrayList<>();
			for (Future<MvcResult> future : futures) {
				results.add(future.get(30, TimeUnit.SECONDS));
			}
			return results;
		}
		finally {
			executor.shutdownNow();
		}
	}

	private String payload(String total) {
		return """
				{"restaurant_id":"%s","total":%s,"delivery_lat":21.1502,"delivery_lng":79.0921,"delivery_address":"Demo Customer Address"}
				""".formatted(restaurant.getId(), total);
	}

	private RegisterResult registerAndLogin(String email) throws Exception {
		String registerBody = mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s","display_name":"Demo User"}
								""".formatted(email, PASSWORD)))
				.andReturn().getResponse().getContentAsString();
		UUID actorId = UUID.fromString(JsonPath.read(registerBody, "$.actor_id"));

		String loginBody = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}
								""".formatted(email, PASSWORD)))
				.andReturn().getResponse().getContentAsString();
		String token = JsonPath.read(loginBody, "$.access_token");

		return new RegisterResult(token, actorId);
	}

	private record RegisterResult(String token, UUID actorId) {
	}

}
