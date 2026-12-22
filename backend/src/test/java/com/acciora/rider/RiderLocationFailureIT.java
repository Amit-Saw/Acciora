package com.acciora.rider;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class RiderLocationFailureIT extends IntegrationTestSupport {

	private static final String PASSWORD = "A-strong-passw0rd!";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private RiderRepository riders;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private RiderLocationStore store;

	@Test
	void shouldReturnControlled503WhenLocationStoreFails() throws Exception {
		User user = users.save(new User("rider-failure@example.com", passwordEncoder.encode(PASSWORD), Role.RIDER,
				true));
		Rider rider = riders.save(new Rider(user, "Failure Rider", 2));
		given(store.update(any(), anyDouble(), anyDouble(), any(), any(Duration.class)))
				.willThrow(new RedisConnectionFailureException("Redis is unavailable"));

		String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"rider-failure@example.com","password":"%s"}
								""".formatted(PASSWORD)))
				.andReturn().getResponse().getContentAsString();
		String token = JsonPath.read(body, "$.access_token");

		mvc.perform(post("/api/riders/{id}/location", rider.getId())
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON).content("{\"lat\":21.1,\"lng\":79.1}"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.code").value("LOCATION_SERVICE_UNAVAILABLE"))
				.andExpect(jsonPath("$.status").value(503));
	}
}
