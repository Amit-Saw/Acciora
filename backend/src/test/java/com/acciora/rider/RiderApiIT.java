package com.acciora.rider;

import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.location.RiderLocationStore;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class RiderApiIT extends IntegrationTestSupport {

	private static final String PASSWORD = "A-strong-passw0rd!";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private RiderRepository riders;

	@Autowired
	private CustomerRepository customers;

	@Autowired
	private RiderLocationStore store;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private TokenService tokens;

	private Rider rider;
	private Rider otherRider;
	private String riderToken;
	private String otherRiderToken;
	private String customerToken;
	private String adminToken;

	@BeforeEach
	void setUp() throws Exception {
		rider = createRider("rider-api@example.com", "API Rider");
		riderToken = login("rider-api@example.com");
		otherRider = createRider("rider-other@example.com", "Other Rider");
		otherRiderToken = login("rider-other@example.com");
		User customer = users.save(new User("rider-customer@example.com", passwordEncoder.encode(PASSWORD),
				Role.CUSTOMER, true));
		customers.save(new Customer(customer, "Customer"));
		customerToken = login("rider-customer@example.com");
		users.save(new User("rider-admin@example.com", passwordEncoder.encode(PASSWORD), Role.ADMIN, true));
		adminToken = login("rider-admin@example.com");
	}

	@Test
	void shouldAcceptOwnLocationAndPreserveAvailabilityPreference() throws Exception {
		assertFalse(rider.isAvailable());

		sendLocation(riderToken, rider.getId(), 21.1465, 79.0890).andExpect(status().isOk())
				.andExpect(jsonPath("$.rider_id").value(rider.getId().toString()))
				.andExpect(jsonPath("$.lat").value(21.1465))
				.andExpect(jsonPath("$.lng").value(79.0890))
				.andExpect(jsonPath("$.online").value(true))
				.andExpect(jsonPath("$.updated_at").isNotEmpty());

		mvc.perform(get("/api/riders/{id}", rider.getId()).header("Authorization", "Bearer " + riderToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.online").value(true))
				.andExpect(jsonPath("$.available").value(false));

		mvc.perform(patch("/api/riders/{id}/availability", rider.getId())
						.header("Authorization", "Bearer " + riderToken)
						.contentType(MediaType.APPLICATION_JSON).content("{\"available\":true}"))
				.andExpect(status().isOk());

		sendLocation(riderToken, rider.getId(), 21.1470, 79.0895).andExpect(status().isOk());

		mvc.perform(get("/api/riders/{id}", rider.getId()).header("Authorization", "Bearer " + riderToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.available").value(true));
	}

	@Test
	void shouldRejectInvalidCoordinatesAndMetadata() throws Exception {
		for (String body : new String[] {
				"{\"lat\":91,\"lng\":79}",
				"{\"lat\":21,\"lng\":181}",
				"{\"lng\":79}",
				"{\"lat\":\"abc\",\"lng\":79}",
				"{\"lat\":21,\"lng\":79,\"heading\":360}",
				"{\"lat\":21,\"lng\":79,\"speed_kmh\":-1}"}) {
			mvc.perform(post("/api/riders/{id}/location", rider.getId())
					.header("Authorization", "Bearer " + riderToken)
					.contentType(MediaType.APPLICATION_JSON).content(body))
					.andExpect(status().isBadRequest());
		}
		assertTrue(store.find(rider.getId()).isEmpty());
	}

	@Test
	void shouldConcealOtherRidersLocationUpdate() throws Exception {
		sendLocation(otherRiderToken, rider.getId(), 21.1, 79.1).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RIDER_NOT_FOUND"));
		assertTrue(store.find(rider.getId()).isEmpty());
	}

	@Test
	void shouldRejectHeartbeatForDisabledRiderAfterTokenWasIssued() throws Exception {
		rider.disable();
		riders.saveAndFlush(rider);

		sendLocation(riderToken, rider.getId(), 21.1, 79.1).andExpect(status().isNotFound());

		assertTrue(store.find(rider.getId()).isEmpty());
	}

	@Test
	void shouldRejectHeartbeatForDisabledAccountAfterTokenWasIssued() throws Exception {
		rider.getUser().disable();
		users.saveAndFlush(rider.getUser());

		sendLocation(riderToken, rider.getId(), 21.1, 79.1).andExpect(status().isNotFound());

		assertTrue(store.find(rider.getId()).isEmpty());
	}

	@Test
	void shouldRejectHeartbeatAfterRiderWasDeleted() throws Exception {
		riders.deleteById(rider.getId());
		riders.flush();

		sendLocation(riderToken, rider.getId(), 21.1, 79.1).andExpect(status().isNotFound());

		assertTrue(store.find(rider.getId()).isEmpty());
	}

	@Test
	void shouldRejectStaleSubjectClaimEvenWhenActorIdMatches() throws Exception {
		String staleToken = tokens.issue(otherRider.getUser(), rider.getId());

		sendLocation(staleToken, rider.getId(), 21.1, 79.1).andExpect(status().isNotFound());

		assertTrue(store.find(rider.getId()).isEmpty());
	}

	@Test
	void shouldRejectCustomerLocationUpdate() throws Exception {
		sendLocation(customerToken, rider.getId(), 21.1, 79.1).andExpect(status().isForbidden());
	}

	@Test
	void shouldReturnProfileToOwnerAndAdminButConcealFromOtherRiders() throws Exception {
		mvc.perform(get("/api/riders/{id}", rider.getId()).header("Authorization", "Bearer " + riderToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.display_name").value("API Rider"))
				.andExpect(jsonPath("$.capacity").value(2))
				.andExpect(jsonPath("$.active_assignments").value(0))
				.andExpect(jsonPath("$.available_capacity").value(2))
				.andExpect(jsonPath("$.online").value(false))
				.andExpect(jsonPath("$.last_seen_at").value(org.hamcrest.Matchers.nullValue()));

		mvc.perform(get("/api/riders/{id}", rider.getId()).header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk());

		mvc.perform(get("/api/riders/{id}", rider.getId()).header("Authorization", "Bearer " + otherRiderToken))
				.andExpect(status().isNotFound());
	}

	@Test
	void shouldUpdateAvailabilityForOwnerOnly() throws Exception {
		mvc.perform(patch("/api/riders/{id}/availability", rider.getId())
						.header("Authorization", "Bearer " + riderToken)
						.contentType(MediaType.APPLICATION_JSON).content("{\"available\":true}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.available").value(true))
				.andExpect(jsonPath("$.available_capacity").value(2));

		assertTrue(riders.findById(rider.getId()).orElseThrow().isAvailable());

		mvc.perform(patch("/api/riders/{id}/availability", rider.getId())
						.header("Authorization", "Bearer " + otherRiderToken)
						.contentType(MediaType.APPLICATION_JSON).content("{\"available\":true}"))
				.andExpect(status().isNotFound());

		mvc.perform(patch("/api/riders/{id}/availability", rider.getId())
						.header("Authorization", "Bearer " + customerToken)
						.contentType(MediaType.APPLICATION_JSON).content("{\"available\":true}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void shouldRequireAvailabilityValue() throws Exception {
		mvc.perform(patch("/api/riders/{id}/availability", rider.getId())
						.header("Authorization", "Bearer " + riderToken)
						.contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest());
	}

	private org.springframework.test.web.servlet.ResultActions sendLocation(String token,
			java.util.UUID riderId, double lat, double lng) throws Exception {
		return mvc.perform(post("/api/riders/{id}/location", riderId)
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"lat\":" + lat + ",\"lng\":" + lng + "}"));
	}

	private Rider createRider(String email, String name) {
		User user = users.save(new User(email, passwordEncoder.encode(PASSWORD), Role.RIDER, true));
		return riders.save(new Rider(user, name, 2));
	}

	private String login(String email) throws Exception {
		String body = mvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}
								""".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.access_token");
	}
}
