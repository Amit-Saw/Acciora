package com.acciora.evaluation;

import com.acciora.auth.persistence.UserRepository;
import com.acciora.infrastructure.redis.RedisRiderLocationStore;
import com.acciora.rider.location.RiderLocationProperties;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Import(EvaluationRollbackIT.LocationFailureConfiguration.class)
@TestPropertySource(properties = "acciora.evaluation.enabled=true")
class EvaluationRollbackIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private FailingLocationStore locations;

	@BeforeEach
	void reset() {
		locations.ids.clear();
		locations.reject = false;
		locations.failCleanup = false;
	}

	@AfterEach
	void removeOnlyFailedRequestLocations() {
		locations.ids.forEach(locations::forceRemove);
	}

	@Test
	void shouldRollBackUsersAndCleanPartialLocationWritesAfterRedisFailure() throws Exception {
		assertFailedProvisioningLeavesNoUsers();
		assertEquals(2, locations.ids.size());
		locations.ids.forEach(id -> assertTrue(locations.find(id).isEmpty()));
	}

	@Test
	void shouldRollBackIfInitialLocationWasRejected() throws Exception {
		locations.reject = true;
		assertFailedProvisioningLeavesNoUsers();
		locations.ids.forEach(id -> assertTrue(locations.find(id).isEmpty()));
	}

	@Test
	void shouldPreserveOriginalFailureWhenCleanupAlsoFails() throws Exception {
		locations.failCleanup = true;
		assertFailedProvisioningLeavesNoUsers();
		assertEquals(2, locations.ids.size());
	}

	private void assertFailedProvisioningLeavesNoUsers() throws Exception {
		long before = users.count();
		mvc.perform(post("/api/eval/actors").contentType("application/json").content("""
				{"riders":2,"restaurants":1,"customers":1,"near":{"lat":21.1458,"lng":79.0882},"rider_capacity":2}
				""")).andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.code").value("LOCATION_SERVICE_UNAVAILABLE"));
		assertEquals(before, users.count());
	}

	@TestConfiguration
	static class LocationFailureConfiguration {

		@Bean
		@Primary
		FailingLocationStore failingLocationStore(StringRedisTemplate redis, RiderLocationProperties properties,
				Clock clock) {
			return new FailingLocationStore(redis, properties, clock);
		}
	}

	/** Writes to real Redis before simulating a lost response from the second write. */
	static class FailingLocationStore extends RedisRiderLocationStore {

		private final List<UUID> ids = new ArrayList<>();
		private boolean reject;
		private boolean failCleanup;

		FailingLocationStore(StringRedisTemplate redis, RiderLocationProperties properties, Clock clock) {
			super(redis, properties, clock);
		}

		@Override
		public long update(UUID riderId, double latitude, double longitude, Instant clientTimestamp, Duration freshness) {
			ids.add(riderId);
			long sequence = super.update(riderId, latitude, longitude, clientTimestamp, freshness);
			if (reject) {
				return 0;
			}
			if (ids.size() == 2) {
				throw new RedisConnectionFailureException("Simulated lost Redis write response");
			}
			return sequence;
		}

		@Override
		public void remove(UUID riderId) {
			if (failCleanup) {
				throw new RedisConnectionFailureException("Simulated Redis cleanup failure");
			}
			super.remove(riderId);
		}

		void forceRemove(UUID riderId) {
			super.remove(riderId);
		}
	}
}
