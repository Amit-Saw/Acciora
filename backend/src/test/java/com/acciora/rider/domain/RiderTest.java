package com.acciora.rider.domain;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiderTest {

	private final User user = new User("rider@example.com", "hash", Role.RIDER, true);

	@Test
	void shouldInitializeWithinCapacity() {
		Rider rider = new Rider(user, "Demo Rider", 2);

		assertEquals(0, rider.getActiveAssignments());
		assertEquals(2, rider.getCapacity());
		assertEquals(0, rider.getVersion());
		assertEquals("Demo Rider", rider.getDisplayName());
		assertSame(user, rider.getUser());
		assertFalse(rider.isAvailable());
		assertTrue(rider.isEnabled());
	}

	@Test
	void shouldRejectNonPositiveCapacity() {
		assertThrows(IllegalArgumentException.class, () -> new Rider(user, "Demo Rider", 0));
		assertThrows(IllegalArgumentException.class, () -> new Rider(user, "Demo Rider", -1));
	}

	@Test
	void shouldEnforceActiveAssignmentBounds() {
		Rider rider = new Rider(user, "Demo Rider", 2);

		rider.setActiveAssignments(2);
		assertEquals(2, rider.getActiveAssignments());

		assertThrows(IllegalArgumentException.class, () -> rider.setActiveAssignments(3));
		assertThrows(IllegalArgumentException.class, () -> rider.setActiveAssignments(-1));
	}

}
