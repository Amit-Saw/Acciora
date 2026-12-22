package com.acciora.auth;

import com.acciora.auth.persistence.UserRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class AuthApiIT extends IntegrationTestSupport {

	private static final String PASSWORD = "A-strong-passw0rd!";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Test
	void shouldRegisterCustomerAndReturnActorIdentity() throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"Customer@Example.COM","password":"%s","display_name":"Demo Customer"}
								""".formatted(PASSWORD)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.actor_id").isNotEmpty())
				.andExpect(jsonPath("$.email").value("customer@example.com"))
				.andExpect(jsonPath("$.display_name").value("Demo Customer"))
				.andExpect(jsonPath("$.role").value("CUSTOMER"));

		var user = userRepository.findByEmail("customer@example.com").orElseThrow();
		assertNotEquals(PASSWORD, user.getPasswordHash());
		assertTrue(user.getPasswordHash().startsWith("$argon2"));
	}

	@Test
	void shouldRejectDuplicateEmail() throws Exception {
		register("duplicate@example.com").andExpect(status().isCreated());

		register("Duplicate@Example.com").andExpect(status().isConflict());
	}

	@Test
	void shouldPreventPublicPrivilegedRegistration() throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"admin@example.com","password":"%s","display_name":"Sneaky Admin","role":"ADMIN"}
								""".formatted(PASSWORD)))
				.andExpect(status().isForbidden());
	}

	@Test
	void shouldLoginAndIssueTokenWithActorClaims() throws Exception {
		register("login@example.com").andExpect(status().isCreated());

		String body = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"Login@Example.com","password":"%s"}
								""".formatted(PASSWORD)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.token_type").value("Bearer"))
				.andExpect(jsonPath("$.expires_in").value(1800))
				.andExpect(jsonPath("$.user.role").value("CUSTOMER"))
				.andReturn().getResponse().getContentAsString();

		String token = JsonPath.read(body, "$.access_token");
		Jwt jwt = jwtDecoder.decode(token);

		assertEquals("acciora", jwt.getClaimAsString("iss"));
		assertEquals("CUSTOMER", jwt.getClaimAsString("role"));
		assertNotNull(jwt.getClaimAsString("actor_id"));
		assertNotNull(jwt.getSubject());
		assertNotNull(jwt.getId());
		assertNotNull(jwt.getExpiresAt());
	}

	@Test
	void shouldRejectWrongPassword() throws Exception {
		register("wrong-password@example.com").andExpect(status().isCreated());

		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"wrong-password@example.com","password":"not-the-right-one"}
								"""))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void shouldRejectUnknownEmail() throws Exception {
		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"nobody@example.com","password":"%s"}
								""".formatted(PASSWORD)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void shouldReturnCurrentUserForValidToken() throws Exception {
		String token = registerAndLogin("me@example.com");

		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("me@example.com"))
				.andExpect(jsonPath("$.role").value("CUSTOMER"))
				.andExpect(jsonPath("$.enabled").value(true))
				.andExpect(jsonPath("$.actor_id").isNotEmpty());
	}

	@Test
	void shouldRejectMeWithoutToken() throws Exception {
		mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void shouldRejectInvalidRegistrationPayload() throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"invalid-email","password":"short","display_name":"X"}
								"""))
				.andExpect(status().isBadRequest());
	}

	private ResultActions register(String email) throws Exception {
		return mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email":"%s","password":"%s","display_name":"Demo User"}
						""".formatted(email, PASSWORD)));
	}

	private String registerAndLogin(String email) throws Exception {
		register(email).andExpect(status().isCreated());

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
