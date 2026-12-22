package com.acciora.rider;

import com.acciora.rider.location.NearbyRider;
import com.acciora.rider.location.RiderLocation;
import com.acciora.rider.location.RiderLocationProperties;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

class RiderLocationStoreIT extends IntegrationTestSupport {

	private static final double LAT = 21.1458;

	private static final double LNG = 79.0882;

	@Autowired
	private RiderLocationStore store;

	@Autowired
	private RiderLocationProperties properties;

	@Autowired
	private StringRedisTemplate redis;

	private UUID riderId;

	@BeforeEach
	void setUp() {
		riderId = UUID.randomUUID();
	}

	@Test
	void shouldStoreAndRetrieveCoordinatesAtomically() {
		long sequence = store.update(riderId, LAT, LNG, Instant.now(), Duration.ofSeconds(60));

		RiderLocation location = store.find(riderId).orElseThrow();
		assertEquals(1, sequence);
		assertEquals(LAT, location.latitude(), 0.000001);
		assertEquals(LNG, location.longitude(), 0.000001);
		assertEquals(sequence, location.sequence());
		assertNotNull(location.updatedAt());

		Map<Object, Object> hash = redis.opsForHash().entries(locationKey(riderId));
		assertEquals(5, hash.size(), "lat, lng, receivedAt, clientTs and sequence must be written together");
	}

	@Test
	void shouldAssignIncreasingSequences() {
		long first = store.update(riderId, LAT, LNG, null, Duration.ofSeconds(60));
		long second = store.update(riderId, LAT + 0.001, LNG, null, Duration.ofSeconds(60));

		assertEquals(first + 1, second);
		assertEquals(second, store.find(riderId).orElseThrow().sequence());
	}

	@Test
	void shouldRejectStaleClientTimestampWithoutPartialOverwrite() {
		Instant newer = Instant.parse("2026-12-22T10:00:10Z");
		Instant older = Instant.parse("2026-12-22T10:00:00Z");
		store.update(riderId, LAT, LNG, newer, Duration.ofSeconds(60));
		Map<Object, Object> before = redis.opsForHash().entries(locationKey(riderId));

		long rejected = store.update(riderId, LAT + 1, LNG + 1, older, Duration.ofSeconds(60));

		assertEquals(0, rejected);
		assertEquals(before, redis.opsForHash().entries(locationKey(riderId)));
		assertEquals(LAT, store.find(riderId).orElseThrow().latitude(), 0.000001);
	}

	@Test
	void shouldReturnEmptyBeforeAnyUpdate() {
		assertTrue(store.find(riderId).isEmpty());
	}

	@Test
	void shouldFindNearbyRidersWithinRadiusOnly() {
		UUID near = UUID.randomUUID();
		UUID far = UUID.randomUUID();
		store.update(near, LAT + 0.01, LNG, null, Duration.ofSeconds(60));
		store.update(far, LAT + 0.5, LNG, null, Duration.ofSeconds(60));

		List<NearbyRider> results = store.findNearby(LAT, LNG, 5, 20);

		assertTrue(results.stream().anyMatch(r -> r.riderId().equals(near)));
		assertTrue(results.stream().noneMatch(r -> r.riderId().equals(far)));
		assertTrue(results.stream().allMatch(r -> r.distanceMeters() > 0));
	}

	@Test
	void shouldExcludeRidersWhoseFreshnessExpired() {
		UUID rider = UUID.randomUUID();
		store.update(rider, LAT, LNG, null, Duration.ofMillis(500));

		await().atMost(Duration.ofSeconds(5))
				.until(() -> !Boolean.TRUE.equals(redis.hasKey(freshKey(rider))));

		assertTrue(store.findNearby(LAT, LNG, 5, 20).stream().noneMatch(r -> r.riderId().equals(rider)));
		assertTrue(store.find(rider).isPresent(), "metadata is retained for diagnostics");
	}

	@Test
	void shouldKeepMetadataOutsideRedisGeoLatitudeRange() {
		UUID polar = UUID.randomUUID();
		store.update(polar, 89.5, LNG, null, Duration.ofSeconds(60));

		assertEquals(89.5, store.find(polar).orElseThrow().latitude(), 0.000001);
		assertTrue(store.findNearby(LAT, LNG, 5000, 20).stream().noneMatch(r -> r.riderId().equals(polar)),
				"unsupported GEO coordinates must not be silently clamped");
	}

	@Test
	void shouldRemoveAllLocationState() {
		store.update(riderId, LAT, LNG, null, Duration.ofSeconds(60));
		store.update(UUID.randomUUID(), LAT, LNG, null, Duration.ofSeconds(60));

		store.remove(riderId);

		assertTrue(store.find(riderId).isEmpty());
		assertTrue(store.findNearby(LAT, LNG, 5, 20).stream().noneMatch(r -> r.riderId().equals(riderId)));
		assertNull(redis.opsForZSet().score(lastSeenKey(), riderId.toString()));
		assertFalse(Boolean.TRUE.equals(redis.hasKey(freshKey(riderId))));
	}

	@Test
	void shouldRejectInvalidCoordinatesAndDurationsBeforeTouchingRedis() {
		for (double invalid : new double[] {91, -91, Double.NaN}) {
			assertThrows(IllegalArgumentException.class,
					() -> store.update(riderId, invalid, LNG, null, Duration.ofSeconds(60)));
		}
		for (double invalid : new double[] {181, -181, Double.POSITIVE_INFINITY}) {
			assertThrows(IllegalArgumentException.class,
					() -> store.update(riderId, LAT, invalid, null, Duration.ofSeconds(60)));
		}
		assertThrows(IllegalArgumentException.class, () -> store.findNearby(91, 0, 5, 20));
		assertThrows(IllegalArgumentException.class, () -> store.findNearby(0, 181, 5, 20));
		assertThrows(IllegalArgumentException.class,
				() -> store.update(riderId, LAT, LNG, null, Duration.ZERO));
		assertThrows(IllegalArgumentException.class,
				() -> store.update(riderId, LAT, LNG, null, Duration.ofSeconds(-1)));
		assertTrue(store.find(riderId).isEmpty());
	}

	@Test
	void shouldCleanStaleGeoMembersButNeverNewlyRefreshedOnes() throws InterruptedException {
		UUID stale = UUID.randomUUID();
		UUID refreshed = UUID.randomUUID();
		store.update(stale, LAT, LNG, null, Duration.ofSeconds(60));
		store.update(refreshed, LAT, LNG, null, Duration.ofSeconds(60));
		Instant cutoff = Instant.now().plusMillis(50);
		Thread.sleep(60);
		store.update(refreshed, LAT, LNG, null, Duration.ofSeconds(60));

		java.util.List<UUID> removedIds = store.cleanup(cutoff, 100);

		assertFalse(removedIds.isEmpty());
		assertTrue(removedIds.contains(stale));
		assertFalse(removedIds.contains(refreshed));
		assertNull(redis.opsForZSet().score(lastSeenKey(), stale.toString()));
		assertNotNull(redis.opsForZSet().score(lastSeenKey(), refreshed.toString()),
				"cleanup must recheck the latest update before removal");
	}

	@Test
	void shouldApplyConfiguredKeyNamespace() {
		store.update(riderId, LAT, LNG, null, Duration.ofSeconds(60));

		assertTrue(properties.keyPrefix().startsWith("acciora:"));
		assertTrue(Boolean.TRUE.equals(redis.hasKey(properties.keyPrefix() + "rider:" + riderId + ":location")));
	}

	private String locationKey(UUID id) {
		return properties.keyPrefix() + "rider:" + id + ":location";
	}

	private String freshKey(UUID id) {
		return properties.keyPrefix() + "rider:" + id + ":fresh";
	}

	private String lastSeenKey() {
		return properties.keyPrefix() + "riders:last-seen";
	}
}
