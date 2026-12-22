package com.acciora.rider;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.rider.application.RiderEligibilityService;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.location.NearbyRider;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

@Transactional
class RiderEligibilityIT extends IntegrationTestSupport {

	private double lat;

	private double lng;

	@org.junit.jupiter.api.BeforeEach
	void useIsolatedArea() {
		// A unique area per test method keeps the shared Redis GEO index from
		// accumulating riders across tests.
		lat = -60 + Math.random() * 120;
		lng = -170 + Math.random() * 340;
	}

	@Autowired
	private RiderEligibilityService eligibility;

	@Autowired
	private RiderRepository riders;

	@Autowired
	private UserRepository users;

	@Autowired
	private RiderLocationStore locations;

	@Test
	void shouldReturnOnlyFreshAvailableEnabledRidersWithCapacity() {
		Rider eligible = createRider("eligible", true, 2);
		Rider unavailable = createRider("unavailable", true, 2);
		unavailable.updateAvailability(false);
		Rider atCapacity = createRider("capacity", true, 1);
		atCapacity.setActiveAssignments(1);
		Rider disabled = createRider("disabled", true, 2);
		disabled.disable();
		riders.saveAndFlush(disabled);
		Rider offline = createRider("offline", false, 2);
		Rider far = createRider("far", true, 2);
		locations.update(far.getId(), lat + 0.5, lng, null, Duration.ofSeconds(60));

		List<UUID> ids = ids(eligibility.eligibleNearbyRiders(lat, lng, 5, 20));

		assertTrue(ids.contains(eligible.getId()));
		for (Rider rider : List.of(unavailable, atCapacity, disabled, offline, far)) {
			assertFalse(ids.contains(rider.getId()), rider.getDisplayName() + " must not be eligible");
		}
	}

	@Test
	void shouldOrderCandidatesByDistance() {
		Rider near = createRider("near", true, 2);
		Rider farther = createRider("farther", true, 2);
		locations.update(farther.getId(), lat + 0.02, lng, null, Duration.ofSeconds(60));
		locations.update(near.getId(), lat + 0.001, lng, null, Duration.ofSeconds(60));

		List<UUID> ids = ids(eligibility.eligibleNearbyRiders(lat, lng, 5, 20));

		assertTrue(ids.indexOf(near.getId()) < ids.indexOf(farther.getId()));
	}

	@Test
	void shouldBreakDistanceTiesDeterministicallyByRiderId() {
		Rider first = createRider("tie-a", false, 2);
		Rider second = createRider("tie-b", false, 2);
		locations.update(first.getId(), lat, lng, null, Duration.ofSeconds(60));
		locations.update(second.getId(), lat, lng, null, Duration.ofSeconds(60));

		List<UUID> ids = ids(eligibility.eligibleNearbyRiders(lat, lng, 5, 20));
		List<UUID> expected = new java.util.ArrayList<>(List.of(first.getId(), second.getId()));
		expected.sort(java.util.Comparator.naturalOrder());

		assertEquals(expected, ids);
	}

	@Test
	void shouldRestoreEligibilityAfterFreshUpdate() {
		Rider rider = createRider("expiring", true, 2);
		locations.update(rider.getId(), lat, lng, null, Duration.ofMillis(500));
		await().atMost(Duration.ofSeconds(5)).until(() -> !ids(
				eligibility.eligibleNearbyRiders(lat, lng, 5, 20)).contains(rider.getId()));

		locations.update(rider.getId(), lat, lng, null, Duration.ofSeconds(60));

		assertTrue(ids(eligibility.eligibleNearbyRiders(lat, lng, 5, 20)).contains(rider.getId()));
	}

	@Test
	void shouldKeepOnlineAndAvailabilityDistinct() {
		Rider rider = createRider("online-unavailable", true, 2);
		rider.updateAvailability(false);

		assertTrue(locations.find(rider.getId()).isPresent(), "rider is online with a fresh location");
		assertFalse(ids(eligibility.eligibleNearbyRiders(lat, lng, 5, 20)).contains(rider.getId()),
				"online does not imply available");
	}

	private List<UUID> ids(List<NearbyRider> nearby) {
		return nearby.stream().map(NearbyRider::riderId).toList();
	}

	private Rider createRider(String name, boolean withLocation, int capacity) {
		String suffix = UUID.randomUUID().toString();
		User user = users.save(new User(name + "-" + suffix + "@example.com", "hash", Role.RIDER, true));
		Rider rider = riders.saveAndFlush(new Rider(user, name, capacity));
		rider.updateAvailability(true);
		if (withLocation) {
			locations.update(rider.getId(), lat + 0.001, lng, null, Duration.ofSeconds(60));
		}
		return riders.saveAndFlush(rider);
	}
}
