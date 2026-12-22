package com.acciora.order.domain;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.customer.domain.Customer;
import com.acciora.restaurant.domain.Restaurant;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderTest {

	private final Customer customer = new Customer(
			new User("customer@example.com", "hash", Role.CUSTOMER, true), "Demo Customer");

	private final Restaurant restaurant = new Restaurant(
			new User("restaurant@example.com", "hash", Role.RESTAURANT, true), "Demo Kitchen", 21.1458, 79.0882,
			"Demo Address");

	@Test
	void shouldRejectSkippedRiderTransition() {
		Order order = new Order(customer, restaurant, BigDecimal.TEN, "INR", 0, 0, null);
		assertThrows(com.acciora.shared.error.BusinessConflictException.class,
				() -> order.transitionTo(OrderStatus.DELIVERED, Role.RIDER, Instant.EPOCH, null));
	}

	@Test
	void shouldInitializeLifecycleDefaultsAndPickupSnapshot() {
		Order order = new Order(customer, restaurant, new BigDecimal("450.5"), "inr", 21.1502, 79.0921, "Address");

		assertEquals(OrderStatus.PLACED, order.getStatus());
		assertEquals(PaymentStatus.PENDING, order.getPaymentStatus());
		assertEquals("INR", order.getCurrency());
		assertEquals(new BigDecimal("450.50"), order.getTotal());
		assertEquals(restaurant.getLatitude(), order.getPickupLatitude(), 0.000001);
		assertEquals(restaurant.getLongitude(), order.getPickupLongitude(), 0.000001);
	}

	@Test
	void shouldRejectInvalidTotals() {
		assertThrows(IllegalArgumentException.class,
				() -> new Order(customer, restaurant, null, "INR", 0, 0, null));
		assertThrows(IllegalArgumentException.class,
				() -> new Order(customer, restaurant, new BigDecimal("-1.00"), "INR", 0, 0, null));
	}

	@Test
	void shouldRejectInvalidCurrency() {
		assertThrows(IllegalArgumentException.class,
				() -> new Order(customer, restaurant, BigDecimal.TEN, null, 0, 0, null));
		assertThrows(IllegalArgumentException.class,
				() -> new Order(customer, restaurant, BigDecimal.TEN, "RUPEE", 0, 0, null));
	}

	@Test
	void shouldRejectInvalidDeliveryCoordinates() {
		assertThrows(IllegalArgumentException.class,
				() -> new Order(customer, restaurant, BigDecimal.TEN, "INR", 91, 0, null));
		assertThrows(IllegalArgumentException.class,
				() -> new Order(customer, restaurant, BigDecimal.TEN, "INR", 0, 181, null));
	}

}
