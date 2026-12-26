package com.acciora.infrastructure.redis;

import com.acciora.rider.location.NearbyRider;
import com.acciora.rider.location.RiderLocation;
import com.acciora.rider.location.RiderLocationProperties;
import com.acciora.rider.location.RiderLocationStore;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Metrics;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.domain.geo.GeoReference;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
public class RedisRiderLocationStore implements RiderLocationStore {

	private static final DefaultRedisScript<List> UPDATE_SCRIPT = loadListScript("redis/rider-location-update.lua");

	private static final DefaultRedisScript<List> CLEANUP_SCRIPT = loadListScript("redis/rider-location-cleanup.lua");

	private final StringRedisTemplate redis;

	private final RiderLocationProperties properties;

	private final Clock clock;

	public RedisRiderLocationStore(StringRedisTemplate redis, RiderLocationProperties properties, Clock clock) {
		this.redis = redis;
		this.properties = properties;
		this.clock = clock;
	}

	@Override
	public long update(UUID riderId, double latitude, double longitude, Instant clientTimestamp, Duration freshness) {
		return updateAndReturn(riderId, latitude, longitude, clientTimestamp, freshness)
				.map(RiderLocation::sequence)
				.orElse(0L);
	}

	@Override
	public Optional<RiderLocation> updateAndReturn(UUID riderId, double latitude, double longitude,
			Instant clientTimestamp, Duration freshness) {
		validateCoordinates(latitude, longitude);
		if (freshness.isNegative() || freshness.isZero()) {
			throw new IllegalArgumentException("Freshness duration must be positive");
		}
		long serverMillis = clock.millis();
		List<?> result = redis.execute(UPDATE_SCRIPT,
				List.of(locationKey(riderId), geoKey(), sequenceKey(riderId), freshKey(riderId), lastSeenKey()),
				riderId.toString(), Double.toString(latitude), Double.toString(longitude),
				clientTimestamp == null ? "" : clientTimestamp.toString(), Long.toString(serverMillis),
				Long.toString(freshness.toMillis()));
		if (result == null || result.isEmpty()) {
			return Optional.empty();
		}
		long sequence = Long.parseLong(result.get(0).toString());
		if (sequence == 0) {
			return Optional.empty();
		}
		long committedMillis = result.size() > 1 ? Long.parseLong(result.get(1).toString()) : serverMillis;
		return Optional.of(new RiderLocation(riderId, latitude, longitude,
				Instant.ofEpochMilli(committedMillis), sequence));
	}

	@Override
	public Optional<RiderLocation> find(UUID riderId) {
		Map<Object, Object> hash = redis.opsForHash().entries(locationKey(riderId));
		if (hash.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(new RiderLocation(riderId, Double.parseDouble(text(hash, "lat")),
				Double.parseDouble(text(hash, "lng")),
				Instant.ofEpochMilli(Long.parseLong(text(hash, "receivedAt"))),
				Long.parseLong(text(hash, "sequence"))));
	}

	@Override
	public List<NearbyRider> findNearby(double latitude, double longitude, double radiusKm, int limit) {
		validateCoordinates(latitude, longitude);
		GeoResults<RedisGeoCommands.GeoLocation<String>> results = redis.opsForGeo().search(geoKey(),
				GeoReference.fromCoordinate(longitude, latitude),
				new Distance(radiusKm, Metrics.KILOMETERS),
				RedisGeoCommands.GeoSearchCommandArgs.newGeoSearchArgs().includeDistance().sortAscending()
						.limit(limit));
		List<NearbyRider> riders = new ArrayList<>();
		if (results == null) {
			return riders;
		}
		List<GeoResult<RedisGeoCommands.GeoLocation<String>>> candidates = results.getContent();
		if (candidates.isEmpty()) {
			return riders;
		}
		RedisSerializer<String> serializer = redis.getStringSerializer();
		List<Object> freshMarkers = redis.executePipelined((RedisCallback<Object>) connection -> {
			for (GeoResult<RedisGeoCommands.GeoLocation<String>> candidate : candidates) {
				UUID riderId = UUID.fromString(candidate.getContent().getName());
				connection.keyCommands().exists(serializer.serialize(freshKey(riderId)));
			}
			return null;
		});
		if (freshMarkers.size() != candidates.size()) {
			throw new IllegalStateException("Redis freshness pipeline returned an unexpected result count");
		}
		for (int index = 0; index < candidates.size(); index++) {
			if (Boolean.TRUE.equals(freshMarkers.get(index))) {
				GeoResult<RedisGeoCommands.GeoLocation<String>> candidate = candidates.get(index);
				UUID riderId = UUID.fromString(candidate.getContent().getName());
				riders.add(new NearbyRider(riderId, candidate.getDistance().getValue()));
			}
		}
		return riders;
	}

	@Override
	public List<UUID> cleanup(Instant cutoff, int batchSize) {
		List<?> removed = redis.execute(CLEANUP_SCRIPT, List.of(lastSeenKey(), geoKey()),
				Long.toString(cutoff.toEpochMilli()), Integer.toString(batchSize), prefix() + "rider:");
		return (removed == null) ? List.of()
				: removed.stream().map(id -> UUID.fromString(id.toString())).toList();
	}

	@Override
	public void remove(UUID riderId) {
		redis.delete(locationKey(riderId));
		redis.delete(sequenceKey(riderId));
		redis.delete(freshKey(riderId));
		redis.opsForZSet().remove(lastSeenKey(), riderId.toString());
		redis.opsForGeo().remove(geoKey(), riderId.toString());
	}

	private static void validateCoordinates(double latitude, double longitude) {
		if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
			throw new IllegalArgumentException("Latitude must be finite and between -90 and 90");
		}
		if (!Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
			throw new IllegalArgumentException("Longitude must be finite and between -180 and 180");
		}
	}

	private static String text(Map<Object, Object> hash, String field) {
		return String.valueOf(hash.get(field));
	}

	private String prefix() {
		return properties.keyPrefix();
	}

	private String locationKey(UUID riderId) {
		return prefix() + "rider:" + riderId + ":location";
	}

	private String sequenceKey(UUID riderId) {
		return prefix() + "rider:" + riderId + ":seq";
	}

	private String freshKey(UUID riderId) {
		return prefix() + "rider:" + riderId + ":fresh";
	}

	private String geoKey() {
		return prefix() + "geo:riders";
	}

	private String lastSeenKey() {
		return prefix() + "riders:last-seen";
	}

	private static DefaultRedisScript<List> loadListScript(String resource) {
		try (var input = new ClassPathResource(resource).getInputStream()) {
			DefaultRedisScript<List> script = new DefaultRedisScript<>();
			script.setScriptText(new String(input.readAllBytes(), StandardCharsets.UTF_8));
			script.setResultType(List.class);
			return script;
		}
		catch (IOException exception) {
			throw new UncheckedIOException("Rider location script is unavailable", exception);
		}
	}
}
