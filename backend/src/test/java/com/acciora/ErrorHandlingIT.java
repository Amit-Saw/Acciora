package com.acciora;

import com.acciora.auth.TestProtectedController;
import com.acciora.testsupport.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
@Import(TestProtectedController.class)
class ErrorHandlingIT extends IntegrationTestSupport {

	private static final String PASSWORD = "A-strong-passw0rd!";

	@Autowired
	private MockMvc mockMvc;

	@Test
	void shouldReturnStructuredValidationErrorWithProvidedRequestId() throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.header("X-Request-ID", "test-request-123")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"invalid-email","password":"short","display_name":"X"}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(header().string("X-Request-ID", "test-request-123"))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.request_id").value("test-request-123"))
				.andExpect(jsonPath("$.path").value("/api/auth/register"))
				.andExpect(jsonPath("$.details").isArray())
				.andExpect(jsonPath("$.details[0].field").isNotEmpty())
				.andExpect(jsonPath("$.timestamp").isNotEmpty());
	}

	@Test
	void shouldGenerateRequestIdWhenAbsent() throws Exception {
		var result = mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(header().exists("X-Request-ID"))
				.andReturn();

		String headerRequestId = result.getResponse().getHeader("X-Request-ID");
		String bodyRequestId = JsonPath.read(result.getResponse().getContentAsString(), "$.request_id");

		assertEquals(headerRequestId, bodyRequestId);
	}

	@Test
	void shouldNotEchoInvalidRequestId() throws Exception {
		String invalid = "invalid request id with spaces";

		mockMvc.perform(get("/api/auth/me").header("X-Request-ID", invalid))
				.andExpect(status().isUnauthorized())
				.andExpect(header().string("X-Request-ID", not(invalid)));
	}

	@Test
	void shouldReturnStructuredBusinessConflict() throws Exception {
		register("conflict@example.com");

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"conflict@example.com","password":"%s","display_name":"Demo User"}
								""".formatted(PASSWORD)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"))
				.andExpect(jsonPath("$.message").isNotEmpty());
	}

	@Test
	void shouldReturnStructuredInvalidCredentials() throws Exception {
		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"nobody@example.com","password":"%s"}
								""".formatted(PASSWORD)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void shouldReturnStructuredNotFoundForUnknownRoute() throws Exception {
		String token = registerAndLogin("routes@example.com");

		mockMvc.perform(get("/api/does-not-exist").header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
	}

	@Test
	void shouldNotExposeInternalDetailsOnUnexpectedFailure() throws Exception {
		String token = registerAndLogin("boom@example.com");

		mockMvc.perform(get("/api/test/boom").header("Authorization", "Bearer " + token))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.status").value(500))
				.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
				.andExpect(jsonPath("$.message").value("An unexpected error occurred."))
				.andExpect(content().string(not(containsString("IllegalStateException"))));
	}

	@Test
	void shouldExposeOpenApiDocumentation() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.paths['/api/auth/login']").exists());

		mockMvc.perform(get("/docs"))
				.andExpect(status().is3xxRedirection())
				.andExpect(header().string("Location", "/swagger-ui/index.html"));
		mockMvc.perform(get("/swagger-ui/index.html"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Swagger UI")));
		mockMvc.perform(get("/swagger-ui/swagger-ui.css")).andExpect(status().isOk());
		mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void shouldDocumentOrderFieldsUsingTheirJsonWireNames() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.components.schemas.CreateOrderRequest.properties.restaurant_id").exists())
				.andExpect(jsonPath("$.components.schemas.CreateOrderRequest.properties.delivery_lat").exists())
				.andExpect(jsonPath("$.components.schemas.CreateOrderRequest.properties.delivery_lng").exists())
				.andExpect(jsonPath("$.components.schemas.CreateOrderRequest.properties.restaurantId").doesNotExist())
				.andExpect(jsonPath("$.components.schemas.CreateOrderRequest.required",
						org.hamcrest.Matchers.hasItems("restaurant_id", "delivery_lat", "delivery_lng")))
				.andExpect(jsonPath("$.components.schemas.OrderResponse.properties.payment_status").exists())
				.andExpect(jsonPath("$.components.schemas.RiderOfferSummary.properties.offer_id").exists())
				.andExpect(jsonPath("$.components.schemas.SupportQuestionRequest.properties.order_id").exists());
	}

	private void register(String email) throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s","display_name":"Demo User"}
								""".formatted(email, PASSWORD)))
				.andExpect(status().isCreated());
	}

	private String registerAndLogin(String email) throws Exception {
		register(email);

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
