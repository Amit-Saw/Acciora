package com.acciora.restaurant.domain;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RestaurantTest {

	private final User owner = new User("owner@example.com", "hash", Role.RESTAURANT, true);

	@Test
	void shouldAcceptBoundaryCoordinates() {
		assertDoesNotThrow(() -> new Restaurant(owner, "Kitchen", -90, -180, null));
		assertDoesNotThrow(() -> new Restaurant(owner, "Kitchen", 90, 180, null));
		assertDoesNotThrow(() -> new Restaurant(owner, "Kitchen", 0, 0, null));
	}

	@Test
	void shouldRejectInvalidLatitude() {
		assertThrows(IllegalArgumentException.class, () -> new Restaurant(owner, "Kitchen", 90.1, 0, null));
		assertThrows(IllegalArgumentException.class, () -> new Restaurant(owner, "Kitchen", -90.1, 0, null));
		assertThrows(IllegalArgumentException.class, () -> new Restaurant(owner, "Kitchen", Double.NaN, 0, null));
		assertThrows(IllegalArgumentException.class,
				() -> new Restaurant(owner, "Kitchen", Double.POSITIVE_INFINITY, 0, null));
	}

	@Test
	void shouldRejectInvalidLongitude() {
		assertThrows(IllegalArgumentException.class, () -> new Restaurant(owner, "Kitchen", 0, 180.1, null));
		assertThrows(IllegalArgumentException.class, () -> new Restaurant(owner, "Kitchen", 0, -180.1, null));
		assertThrows(IllegalArgumentException.class, () -> new Restaurant(owner, "Kitchen", 0, Double.NaN, null));
		assertThrows(IllegalArgumentException.class,
				() -> new Restaurant(owner, "Kitchen", 0, Double.NEGATIVE_INFINITY, null));
	}

	@Test
	void shouldStartEnabledAndAcceptingOrders() {
		Restaurant restaurant = new Restaurant(owner, "Kitchen", 21.1458, 79.0882, "Demo Address");

		assertTrue(restaurant.isEnabled());
		assertTrue(restaurant.isAcceptingOrders());
		assertEquals("Kitchen", restaurant.getName());
		assertEquals(21.1458, restaurant.getLatitude(), 0.000001);
		assertEquals(79.0882, restaurant.getLongitude(), 0.000001);
		assertEquals("Demo Address", restaurant.getAddress());
	}

}
