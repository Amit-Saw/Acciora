package com.acciora.auth;

import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@TestPropertySource(properties =
		"acciora.cors.allowed-origins=http://localhost:5173, https://acciora-example.vercel.app")
class CorsIT extends IntegrationTestSupport {

	private static final String FRONTEND = "http://localhost:5173";

	@Autowired private MockMvc mvc;

	@Test
	void shouldAllowConfiguredOriginPreflightForApiRequests() throws Exception {
		MvcResult result = mvc.perform(options("/api/orders")
				.header(HttpHeaders.ORIGIN, FRONTEND)
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
						"authorization,content-type,idempotency-key"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND))
				.andReturn();
		String allowed = result.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS);
		assertTrue(allowed != null && allowed.toLowerCase().contains("authorization"));
		assertTrue(allowed.toLowerCase().contains("idempotency-key"));
	}

	@Test
	void shouldAddCorsHeadersToOrdinaryResponsesIncludingErrors() throws Exception {
		mvc.perform(get("/api/orders").header(HttpHeaders.ORIGIN, FRONTEND))
				.andExpect(status().isUnauthorized())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND));
	}

	@Test
	void shouldAllowTheSecondConfiguredOriginAfterTrimming() throws Exception {
		mvc.perform(options("/api/orders/track")
				.header(HttpHeaders.ORIGIN, "https://acciora-example.vercel.app")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
						"https://acciora-example.vercel.app"));
	}

	@Test
	void shouldRejectUnlistedOrigins() throws Exception {
		MvcResult result = mvc.perform(options("/api/orders")
				.header(HttpHeaders.ORIGIN, "https://unrelated.example")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
				.andExpect(status().isForbidden())
				.andReturn();
		assertTrue(result.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN) == null);
	}
}
