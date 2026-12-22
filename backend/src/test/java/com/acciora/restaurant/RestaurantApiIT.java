package com.acciora.restaurant;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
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
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class RestaurantApiIT extends IntegrationTestSupport {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RestaurantRepository restaurantRepository;

	private String customerToken;

	private Restaurant acceptingRestaurant;

	private String suffix;

	@BeforeEach
	void setUp() throws Exception {
		suffix = UUID.randomUUID().toString().substring(0, 8);
		customerToken = registerAndLoginCustomer("browser@example.com");

		acceptingRestaurant = createRestaurant("Accepting Kitchen " + suffix, true, true, 21.1458, 79.0882);
		createRestaurant("Busy Kitchen " + suffix, true, false, 21.1500, 79.0900);
		createRestaurant("Disabled Kitchen " + suffix, false, true, 21.1400, 79.0800);
	}

	@Test
	void shouldListOnlyDiscoverableRestaurantsByDefault() throws Exception {
		mockMvc.perform(get("/api/restaurants")
						.param("search", suffix)
						.header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.restaurants.length()").value(1))
				.andExpect(jsonPath("$.restaurants[0].name").value("Accepting Kitchen " + suffix))
				.andExpect(jsonPath("$.restaurants[0].accepting_orders").value(true))
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(20))
				.andExpect(jsonPath("$.total_elements").value(1))
				.andExpect(jsonPath("$.total_pages").value(1));
	}

	@Test
	void shouldFilterByAvailabilityAndSearch() throws Exception {
		mockMvc.perform(get("/api/restaurants")
						.param("search", suffix)
						.param("accepting_orders", "false")
						.header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.restaurants.length()").value(1))
				.andExpect(jsonPath("$.restaurants[0].name").value("Busy Kitchen " + suffix));

		mockMvc.perform(get("/api/restaurants")
						.param("search", suffix)
						.param("accepting_orders", "false")
						.header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.restaurants.length()").value(1))
				.andExpect(jsonPath("$.restaurants[0].name").value("Busy Kitchen " + suffix));
	}

	@Test
	void shouldTreatBlankSearchAsNoFilter() throws Exception {
		mockMvc.perform(get("/api/restaurants")
						.param("search", "   ")
						.header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.restaurants").isArray());
	}

	@Test
	void shouldReturnRestaurantDetails() throws Exception {
		mockMvc.perform(get("/api/restaurants/{id}", acceptingRestaurant.getId())
						.header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(acceptingRestaurant.getId().toString()))
				.andExpect(jsonPath("$.name").value("Accepting Kitchen " + suffix))
				.andExpect(jsonPath("$.lat").value(21.1458))
				.andExpect(jsonPath("$.lng").value(79.0882));
	}

	@Test
	void shouldReturnNotFoundForUnknownRestaurant() throws Exception {
		mockMvc.perform(get("/api/restaurants/{id}", "00000000-0000-0000-0000-000000000000")
						.header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESTAURANT_NOT_FOUND"));
	}

	@Test
	void shouldRequireAuthentication() throws Exception {
		mockMvc.perform(get("/api/restaurants")).andExpect(status().isUnauthorized());
	}

	@Test
	void shouldRejectExcessivePageSize() throws Exception {
		mockMvc.perform(get("/api/restaurants")
						.param("size", "101")
						.header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isBadRequest());
	}

	private Restaurant createRestaurant(String name, boolean enabled, boolean acceptingOrders, double lat, double lng) {
		User user = userRepository.save(new User(name.replace(" ", ".") + "@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant = new Restaurant(user, name, lat, lng, "Demo Address");
		restaurant.updateEnabled(enabled);
		restaurant.updateAvailability(acceptingOrders);
		return restaurantRepository.saveAndFlush(restaurant);
	}

	private String registerAndLoginCustomer(String email) throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"A-strong-passw0rd!","display_name":"Demo Customer"}
								""".formatted(email)))
				.andExpect(status().isCreated());

		String body = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"A-strong-passw0rd!"}
								""".formatted(email)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		return JsonPath.read(body, "$.access_token");
	}

}
