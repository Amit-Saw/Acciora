package com.acciora.evaluation;

import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@TestPropertySource(properties = "EVAL_ENABLED=true")
class EvaluationActorsIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private RiderRepository riders;
	@Autowired private RiderLocationStore locations;
	@Autowired private JwtDecoder decoder;
	@Autowired private PlatformTransactionManager transactions;

	private final ObjectMapper mapper = new ObjectMapper();
	private final List<UUID> userIds = new ArrayList<>();
	private final List<UUID> customerIds = new ArrayList<>();
	private final List<UUID> restaurantIds = new ArrayList<>();
	private final List<UUID> riderIds = new ArrayList<>();

	@AfterEach
	void removeOnlyCreatedFixtures() {
		riderIds.forEach(locations::remove);
		new TransactionTemplate(transactions).executeWithoutResult(status -> {
			riders.deleteAllByIdInBatch(riderIds);
			restaurants.deleteAllByIdInBatch(restaurantIds);
			customers.deleteAllByIdInBatch(customerIds);
			users.deleteAllByIdInBatch(userIds);
		});
	}

	@Test
	void shouldPersistExactActorCountsAndIssueOrdinaryRoleSpecificTokens() throws Exception {
		long before = users.count();
		JsonNode response = generate(2, 1, 2, 3);
		assertEquals(Set.of("riders", "restaurants", "customers"), fields(response));
		assertEquals(before + 5, users.count());
		for (String group : List.of("riders", "restaurants", "customers")) {
			for (JsonNode actor : response.get(group)) {
				assertEquals(group.equals("riders") ? Set.of("id", "token", "capacity") : Set.of("id", "token"),
						fields(actor));
				String role = switch (group) {
					case "riders" -> "RIDER";
					case "restaurants" -> "RESTAURANT";
					default -> "CUSTOMER";
				};
				String token = actor.get("token").asText();
				var jwt = decoder.decode(token);
				assertEquals(role, jwt.getClaimAsString("role"));
				assertEquals(actor.get("id").asText(), jwt.getClaimAsString("actor_id"));
				assertNotEquals(jwt.getSubject(), actor.get("id").asText());
				// Tokens must outlive the complete evaluation workload, not the 30-minute user default.
				assertTrue(jwt.getExpiresAt().isAfter(jwt.getIssuedAt().plusSeconds(14_400 - 60)),
						"evaluation token lifetime=" + java.time.Duration.between(jwt.getIssuedAt(),
								jwt.getExpiresAt()));
				mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
						.andExpect(status().isOk())
						.andExpect(jsonPath("$.actor_id").value(actor.get("id").asText()))
						.andExpect(jsonPath("$.role").value(role));
				mvc.perform(get("/api/orders").header("Authorization", "Bearer " + token))
						.andExpect(status().isOk());
				mvc.perform(get("/api/admin/overview").header("Authorization", "Bearer " + token))
						.andExpect(status().isForbidden());
			}
		}
		for (UUID id : riderIds) {
			var rider = riders.findById(id).orElseThrow();
			assertEquals(3, rider.getCapacity());
			assertTrue(rider.isAvailable());
			assertEquals(0, rider.getActiveAssignments());
			var location = locations.find(id).orElseThrow();
			assertEquals(21.1458, location.latitude());
			assertEquals(79.0882, location.longitude());
			assertTrue(locations.findNearby(21.1458, 79.0882, 1, 100).stream()
					.anyMatch(candidate -> candidate.riderId().equals(id)));
		}
		for (UUID id : restaurantIds) {
			var restaurant = restaurants.findById(id).orElseThrow();
			assertEquals(21.1458, restaurant.getLatitude());
			assertEquals(79.0882, restaurant.getLongitude());
			assertTrue(restaurant.isAcceptingOrders());
		}
	}

	@Test
	void shouldPreserveOwnershipAndLocationUpdateRules() throws Exception {
		JsonNode response = generate(2, 0, 1, 2);
		String token = response.at("/riders/0/token").asText();
		String ownId = response.at("/riders/0/id").asText();
		String otherId = response.at("/riders/1/id").asText();
		mvc.perform(get("/api/riders/" + ownId).header("Authorization", "Bearer " + token))
				.andExpect(status().isOk()).andExpect(jsonPath("$.available").value(true))
				.andExpect(jsonPath("$.online").value(true));
		mvc.perform(get("/api/riders/" + otherId).header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound());
		mvc.perform(post("/api/riders/" + ownId + "/location").header("Authorization", "Bearer " + token)
				.contentType("application/json").content("{\"lat\":21.146,\"lng\":79.089}"))
				.andExpect(status().isOk());
		mvc.perform(post("/api/riders/" + ownId + "/location")
				.header("Authorization", "Bearer " + response.at("/customers/0/token").asText())
				.contentType("application/json").content("{\"lat\":21.146,\"lng\":79.089}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void shouldCreateIndependentSetsWithoutDeletingExistingActors() throws Exception {
		JsonNode first = generate(1, 1, 1, 2);
		JsonNode second = generate(1, 1, 1, 4);
		assertNotEquals(first.at("/riders/0/id"), second.at("/riders/0/id"));
		assertEquals(6, new HashSet<>(userIds).size());
		assertTrue(riders.existsById(UUID.fromString(first.at("/riders/0/id").asText())));
		assertEquals(4, second.at("/riders/0/capacity").asInt());
	}

	@Test
	void shouldSupportRequiredBulkWorkloadAndMaximumActorCount() throws Exception {
		JsonNode workload = generate(100, 10, 100, 2);
		assertEquals(100, workload.get("riders").size());
		assertEquals(10, workload.get("restaurants").size());
		assertEquals(100, workload.get("customers").size());
		JsonNode maximum = generate(0, 0, 1000, 1);
		assertEquals(1000, maximum.get("customers").size());
	}

	@Test
	void shouldAllowEmptyActorSets() throws Exception {
		JsonNode response = generate(0, 0, 0, 1);
		assertTrue(response.get("riders").isEmpty());
		assertTrue(response.get("restaurants").isEmpty());
		assertTrue(response.get("customers").isEmpty());
	}

	@Test
	void shouldPreserveFullRangeCoordinatesWithoutClampingLocations() throws Exception {
		for (String latitude : List.of("90", "-90")) {
			JsonNode response = generate(body(1, 1, 0, 1)
					.replace("21.1458", latitude).replace("79.0882", "-180"));
			UUID riderId = UUID.fromString(response.at("/riders/0/id").asText());
			assertEquals(Double.parseDouble(latitude), locations.find(riderId).orElseThrow().latitude());
			UUID restaurantId = UUID.fromString(response.at("/restaurants/0/id").asText());
			assertEquals(Double.parseDouble(latitude), restaurants.findById(restaurantId).orElseThrow().getLatitude());
			mvc.perform(get("/api/riders/" + riderId)
					.header("Authorization", "Bearer " + response.at("/riders/0/token").asText()))
					.andExpect(status().isOk()).andExpect(jsonPath("$.online").value(true));
		}
	}

	@Test
	void shouldNotGiveGeneratedUsersAReusableLoginPassword() throws Exception {
		generate(0, 0, 1, 1);
		var user = users.findById(userIds.getFirst()).orElseThrow();
		mvc.perform(post("/api/auth/login").contentType("application/json").content("""
				{"email":"%s","password":"evaluation"}
				""".formatted(user.getEmail()))).andExpect(status().isUnauthorized());
	}

	@Test
	void shouldRejectInvalidInputsWithoutPersistingUsers() throws Exception {
		long before = users.count();
		String valid = body(1, 1, 1, 2);
		for (String invalid : List.of(
				valid.replace("\"riders\":1", "\"riders\":-1"),
				valid.replace("\"restaurants\":1", "\"restaurants\":-1"),
				valid.replace("\"customers\":1", "\"customers\":-1"),
				valid.replace("\"riders\":1", "\"riders\":1.5"),
				valid.replace("\"riders\":1", "\"riders\":\"1\""),
				valid.replace("\"riders\":1", "\"riders\":2147483648"),
				valid.replace("\"rider_capacity\":2", "\"rider_capacity\":0"),
				valid.replace("\"rider_capacity\":2", "\"rider_capacity\":1.5"),
				valid.replace("\"lat\":21.1458", "\"lat\":91"),
				valid.replace("\"lng\":79.0882", "\"lng\":181"),
				valid.replace("\"near\":{\"lat\":21.1458,\"lng\":79.0882}", "\"near\":null"),
				valid.replace("\"customers\":1,", ""),
				body(1000, 1, 0, 2),
				body(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, 2))) {
			mvc.perform(post("/api/eval/actors").contentType("application/json").content(invalid))
					.andExpect(status().isBadRequest());
		}
		assertEquals(before, users.count());
	}

	@Test
	void shouldNotCreateActorsThroughOtherHttpMethods() throws Exception {
		mvc.perform(get("/api/eval/actors")).andExpect(status().isUnauthorized());
	}

	private JsonNode generate(int riders, int restaurants, int customers, int capacity) throws Exception {
		return generate(body(riders, restaurants, customers, capacity));
	}

	private JsonNode generate(String body) throws Exception {
		var result = mvc.perform(post("/api/eval/actors").contentType("application/json")
				.content(body))
				.andExpect(status().isOk()).andReturn();
		JsonNode response = mapper.readTree(result.getResponse().getContentAsString());
		track(response, "riders", riderIds);
		track(response, "restaurants", restaurantIds);
		track(response, "customers", customerIds);
		return response;
	}

	private void track(JsonNode response, String field, List<UUID> ids) {
		for (JsonNode actor : response.get(field)) {
			ids.add(UUID.fromString(actor.get("id").asText()));
			userIds.add(UUID.fromString(decoder.decode(actor.get("token").asText()).getSubject()));
		}
	}

	private static String body(int riders, int restaurants, int customers, int capacity) {
		return """
				{"riders":%d,"restaurants":%d,"customers":%d,"near":{"lat":21.1458,"lng":79.0882},"rider_capacity":%d}
				""".formatted(riders, restaurants, customers, capacity);
	}

	private static Set<String> fields(JsonNode node) {
		Set<String> fields = new HashSet<>();
		node.fieldNames().forEachRemaining(fields::add);
		return fields;
	}
}
