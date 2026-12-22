package com.acciora.shared.error;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ErrorResponseTest {

	@Test
	void shouldFallBackToGeneratedRequestIdWhenFilterDidNotRun() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/test");

		ErrorResponse response = ErrorResponse.of(request, 404, "RESOURCE_NOT_FOUND", "Missing.");

		assertNotNull(response.requestId());
		assertEquals("/api/test", response.path());
		assertEquals(404, response.status());
	}

}
