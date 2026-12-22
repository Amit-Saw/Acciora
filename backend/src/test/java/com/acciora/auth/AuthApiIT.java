package com.acciora.auth;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
@Import(TestProtectedController.class)
class AuthApiIT extends IntegrationTestSupport {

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
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtEncoder jwtEncoder;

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

	@Test
	void shouldRejectExpiredToken() throws Exception {
		User user = customerUser("expired@example.com");
		String token = encode(jwtEncoder, user, Instant.now().minusSeconds(3600), Instant.now().minusSeconds(1800),
				"acciora");

		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
	}

	@Test
	void shouldRejectTokenWithUnknownIssuer() throws Exception {
		User user = customerUser("issuer@example.com");
		String token = encode(jwtEncoder, user, Instant.now(), Instant.now().plusSeconds(1800), "another-issuer");

		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void shouldRejectForgedSignature() throws Exception {
		User user = customerUser("forged@example.com");
		SecretKey otherKey = new SecretKeySpec(
				"a-different-signing-key-of-sufficient-length!!".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
		NimbusJwtEncoder forgedEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(otherKey));
		String token = encode(forgedEncoder, user, Instant.now(), Instant.now().plusSeconds(1800), "acciora");

		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
	}

	@Test
	void shouldRejectMalformedToken() throws Exception {
		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer not-a-jwt"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
	}

	@Test
	void shouldReturnStructuredAuthenticationError() throws Exception {
		mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
				.andExpect(jsonPath("$.path").value("/api/auth/me"))
				.andExpect(jsonPath("$.request_id").isNotEmpty())
				.andExpect(jsonPath("$.timestamp").isNotEmpty());
	}

	@Test
	void shouldEnforceRoleRestrictions() throws Exception {
		String customerToken = registerAndLogin("role-customer@example.com");

		mockMvc.perform(get("/api/test/admin-only").header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

		userRepository.save(new User("role-admin@example.com", passwordEncoder.encode(PASSWORD), Role.ADMIN, true));
		String adminToken = login("role-admin@example.com");

		mockMvc.perform(get("/api/test/admin-only").header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(content().string("ok"));
	}

	@Test
	void shouldResolveActorFromAuthenticatedIdentityOnly() throws Exception {
		String tokenA = registerAndLogin("actor-a@example.com");
		String tokenB = registerAndLogin("actor-b@example.com");

		String meA = mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String meB = mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokenB))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		assertEquals("actor-a@example.com", JsonPath.read(meA, "$.email"));
		String actorA = JsonPath.read(meA, "$.actor_id");
		String actorB = JsonPath.read(meB, "$.actor_id");
		assertNotEquals(actorA, actorB);
	}

	@Test
	void shouldResolveActorIdentityForRestaurantAndRider() throws Exception {
		User restaurantUser = userRepository
				.save(new User("rest@example.com", passwordEncoder.encode(PASSWORD), Role.RESTAURANT, true));
		Restaurant restaurant = restaurantRepository
				.save(new Restaurant(restaurantUser, "Demo Kitchen", 21.1458, 79.0882, "Demo Address"));
		User riderUser = userRepository
				.save(new User("ride@example.com", passwordEncoder.encode(PASSWORD), Role.RIDER, true));
		Rider rider = riderRepository.save(new Rider(riderUser, "Demo Rider", 2));

		String restaurantToken = login("rest@example.com");
		String riderToken = login("ride@example.com");

		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + restaurantToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.actor_id").value(restaurant.getId().toString()))
				.andExpect(jsonPath("$.display_name").value("Demo Kitchen"))
				.andExpect(jsonPath("$.role").value("RESTAURANT"));

		mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + riderToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.actor_id").value(rider.getId().toString()))
				.andExpect(jsonPath("$.display_name").value("Demo Rider"))
				.andExpect(jsonPath("$.role").value("RIDER"));
	}

	@Test
	void shouldRejectDisabledUserLogin() throws Exception {
		register("disabled@example.com");

		User user = userRepository.findByEmail("disabled@example.com").orElseThrow();
		user.disable();
		userRepository.saveAndFlush(user);

		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"disabled@example.com","password":"%s"}
								""".formatted(PASSWORD)))
				.andExpect(status().isUnauthorized());
	}

	private User customerUser(String email) {
		User user = userRepository.save(new User(email, passwordEncoder.encode(PASSWORD), Role.CUSTOMER, true));
		customerRepository.save(new Customer(user, "Demo User"));
		return user;
	}

	private String encode(JwtEncoder encoder, User user, Instant issuedAt, Instant expiresAt, String issuer) {
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(issuer)
				.subject(user.getId().toString())
				.issuedAt(issuedAt)
				.expiresAt(expiresAt)
				.id(UUID.randomUUID().toString())
				.claim("role", user.getRole().name())
				.claim("actor_id", user.getId().toString())
				.build();

		return encoder
				.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
				.getTokenValue();
	}

	private ResultActions register(String email) throws Exception {
		return mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email":"%s","password":"%s","display_name":"Demo User"}
						""".formatted(email, PASSWORD)));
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

	private String registerAndLogin(String email) throws Exception {
		register(email).andExpect(status().isCreated());
		return login(email);
	}

}
