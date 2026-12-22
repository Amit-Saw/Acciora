package com.acciora.shared.error;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

	private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

	@Test
	void shouldMapRedisFailureToControlled503() {
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/riders/rider-id/location");

		var response = handler.handleRedisFailure(new RedisConnectionFailureException("Redis is unavailable"),
				request);

		assertEquals(503, response.getStatusCode().value());
		assertEquals("LOCATION_SERVICE_UNAVAILABLE", response.getBody().code());
		assertEquals("/api/riders/rider-id/location", response.getBody().path());
	}
}
