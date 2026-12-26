package com.acciora.infrastructure.redis;

import com.acciora.rider.location.NearbyRider;
import com.acciora.rider.location.RiderLocationProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.GeoOperations;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.domain.geo.GeoReference;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisRiderLocationStoreTest {

	@Mock
	private StringRedisTemplate redis;

	@Mock
	private GeoOperations<String, String> geo;

	@Test
	void shouldPipelineFreshnessChecksAndExcludeStaleCandidates() {
		UUID freshRider = UUID.randomUUID();
		UUID staleRider = UUID.randomUUID();
		when(redis.opsForGeo()).thenReturn(geo);
		when(geo.search(eq("acciora:test:geo:riders"), any(GeoReference.class), any(Distance.class),
				any(RedisGeoCommands.GeoSearchCommandArgs.class)))
				.thenReturn(new GeoResults<>(List.of(
						geoResult(freshRider, 10),
						geoResult(staleRider, 20))));
		when(redis.executePipelined(org.mockito.ArgumentMatchers.<RedisCallback<Object>>any()))
				.thenReturn(List.of(true, false));

		RedisRiderLocationStore store = new RedisRiderLocationStore(redis,
				new RiderLocationProperties("acciora:test:", 60), Clock.systemUTC());
		List<NearbyRider> result = store.findNearby(21.1, 79.1, 5, 50);

		verify(redis).executePipelined(org.mockito.ArgumentMatchers.<RedisCallback<Object>>any());
		assertEquals(List.of(freshRider), result.stream().map(NearbyRider::riderId).toList());
	}

	@Test
	void shouldNotPipelineWhenGeoSearchReturnsNoCandidates() {
		when(redis.opsForGeo()).thenReturn(geo);
		when(geo.search(eq("acciora:test:geo:riders"), any(GeoReference.class), any(Distance.class),
				any(RedisGeoCommands.GeoSearchCommandArgs.class)))
				.thenReturn(new GeoResults<>(List.of()));

		RedisRiderLocationStore store = new RedisRiderLocationStore(redis,
				new RiderLocationProperties("acciora:test:", 60), Clock.systemUTC());

		assertEquals(List.of(), store.findNearby(21.1, 79.1, 5, 50));
		verify(redis, never())
				.executePipelined(org.mockito.ArgumentMatchers.<RedisCallback<Object>>any());
	}

	private GeoResult<RedisGeoCommands.GeoLocation<String>> geoResult(UUID riderId, double distanceKm) {
		var location = new RedisGeoCommands.GeoLocation<>(riderId.toString(), new Point(79.1, 21.1));
		return new GeoResult<>(location, new Distance(distanceKm, Metrics.KILOMETERS));
	}
}
