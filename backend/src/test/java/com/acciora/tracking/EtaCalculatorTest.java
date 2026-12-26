package com.acciora.tracking;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.customer.domain.Customer;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.rider.location.RiderLocation;
import com.acciora.rider.location.RiderLocationProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EtaCalculatorTest {

	private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");

	private final EtaCalculator calculator = new EtaCalculator(new EtaProperties(6371, 1.25, 25, 15, 2),
			new RiderLocationProperties("acciora:test:", 60));

	private final Customer customer = new Customer(
			new User("customer@example.com", "hash", Role.CUSTOMER, true), "Demo Customer");

	private final Restaurant restaurant = new Restaurant(
			new User("restaurant@example.com", "hash", Role.RESTAURANT, true), "Kitchen", 21.1458, 79.0882, null);

	@Test
	void shouldReturnZeroTravelForIdenticalCoordinates() {
		assertEquals(0.0, calculator.haversineKm(21.1, 79.1, 21.1, 79.1), 0.000001);
		assertEquals(0.0, calculator.travelMinutes(21.1, 79.1, 21.1, 79.1), 0.000001);
	}

	@Test
	void shouldCalculateKnownDistanceAndTravelTime() {
		// One degree of latitude is about 111.19 km; road factor 1.25 at 25 km/h.
		double km = calculator.haversineKm(0, 0, 1, 0);
		assertEquals(111.19, km, 0.1);
		assertEquals(km * 1.25 / 25 * 60, calculator.travelMinutes(0, 0, 1, 0), 0.001);
	}

	@Test
	void shouldIncludePreparationAndBothLegsBeforePickup() {
		Order order = acceptedOrder();
		RiderLocation atRestaurant = new RiderLocation(UUID.randomUUID(), 21.1458, 79.0882, NOW, 1);

		EtaEstimate estimate = calculator.calculate(order, atRestaurant, NOW);

		double customerLeg = calculator.travelMinutes(21.1458, 79.0882, order.getDeliveryLatitude(),
				order.getDeliveryLongitude());
		assertEquals(EtaAvailability.AVAILABLE, estimate.availability());
		assertEquals((int) Math.ceil(15 + 2 + customerLeg), estimate.minutes());
		assertEquals(NOW.plusSeconds(estimate.minutes() * 60L), estimate.estimatedArrivalAt());
		assertEquals("HAVERSINE_ESTIMATE", estimate.method());
		assertEquals(NOW, estimate.calculatedAt());
	}

	@Test
	void shouldUseOnlyDeliveryLegAfterPickup() {
		Order order = pickedUpOrder();
		RiderLocation location = new RiderLocation(UUID.randomUUID(), 21.1500, 79.0900, NOW, 2);

		EtaEstimate estimate = calculator.calculate(order, location, NOW);

		double leg = calculator.travelMinutes(21.1500, 79.0900, order.getDeliveryLatitude(),
				order.getDeliveryLongitude());
		assertEquals((int) Math.ceil(leg), estimate.minutes());
	}

	@Test
	void shouldUseLongerOfPreparationOrTravelToRestaurant() {
		Order order = acceptedOrder();
		RiderLocation farther = new RiderLocation(UUID.randomUUID(), 21.0458, 79.0882, NOW, 1);

		double toRestaurant = calculator.travelMinutes(farther.latitude(), farther.longitude(), 21.1458, 79.0882);
		double toCustomer = calculator.travelMinutes(21.1458, 79.0882, order.getDeliveryLatitude(),
				order.getDeliveryLongitude());
		assertTrue(toRestaurant > 15);
		assertEquals((int) Math.ceil(toRestaurant + 2 + toCustomer),
				calculator.calculate(order, farther, NOW).minutes());
	}

	@Test
	void shouldDropPreparationWaitAfterOrderIsReady() {
		Order order = acceptedOrder();
		RiderLocation atRestaurant = new RiderLocation(UUID.randomUUID(), 21.1458, 79.0882, NOW, 1);
		int whilePreparing = calculator.calculate(order, atRestaurant, NOW).minutes();

		order.transitionTo(OrderStatus.READY, Role.RESTAURANT, NOW, null);

		assertEquals(15, whilePreparing - calculator.calculate(order, atRestaurant, NOW).minutes());
	}

	@Test
	void shouldDecreaseDeliveryEtaWhenRiderMovesCloserAfterPickup() {
		Order order = pickedUpOrder();
		RiderLocation farther = new RiderLocation(UUID.randomUUID(), 21.2, 79.2, NOW, 1);
		RiderLocation closer = new RiderLocation(farther.riderId(), 22.0, 80.0, NOW, 2);
		RiderLocation atCustomer = new RiderLocation(farther.riderId(), order.getDeliveryLatitude(),
				order.getDeliveryLongitude(), NOW, 3);

		assertTrue(calculator.calculate(order, farther, NOW).minutes()
				> calculator.calculate(order, closer, NOW).minutes());
		assertEquals(0, calculator.calculate(order, atCustomer, NOW).minutes());
	}

	@Test
	void shouldMarkLocationStaleAtOfflineThreshold() {
		Order order = pickedUpOrder();
		RiderLocation fresh = new RiderLocation(UUID.randomUUID(), 21.1, 79.1, NOW.minusSeconds(59), 1);
		RiderLocation stale = new RiderLocation(fresh.riderId(), 21.1, 79.1, NOW.minusSeconds(60), 2);

		assertEquals(EtaAvailability.AVAILABLE, calculator.calculate(order, fresh, NOW).availability());
		assertEquals(EtaAvailability.STALE, calculator.calculate(order, stale, NOW).availability());
	}

	@Test
	void shouldReportZeroForDeliveredOrder() {
		Order order = pickedUpOrder();
		order.transitionTo(OrderStatus.DELIVERED, Role.RIDER, NOW, null);

		EtaEstimate estimate = calculator.calculate(order, null, NOW);

		assertEquals(EtaAvailability.AVAILABLE, estimate.availability());
		assertEquals(0, estimate.minutes());
	}

	@Test
	void shouldReportUnavailableForCancelledOrderOrMissingLocation() {
		Order order = acceptedOrder();
		assertEquals(EtaAvailability.UNAVAILABLE, calculator.calculate(order, null, NOW).availability());
		assertNull(calculator.calculate(order, null, NOW).minutes());

		order.transitionTo(OrderStatus.CANCELLED, Role.RESTAURANT, NOW, "reason");
		RiderLocation location = new RiderLocation(UUID.randomUUID(), 21.1, 79.1, NOW, 1);
		assertEquals(EtaAvailability.UNAVAILABLE, calculator.calculate(order, location, NOW).availability());
	}

	@Test
	void shouldFlagStaleLocationWithoutHidingIt() {
		Order order = acceptedOrder();
		RiderLocation stale = new RiderLocation(UUID.randomUUID(), 21.1, 79.1, NOW.minusSeconds(120), 1);

		EtaEstimate estimate = calculator.calculate(order, stale, NOW);

		assertEquals(EtaAvailability.STALE, estimate.availability());
		assertNotNull(estimate.minutes());
	}

	@Test
	void shouldNeverReturnNegativeMinutes() {
		Order order = acceptedOrder();
		order.transitionTo(OrderStatus.READY, Role.RESTAURANT, NOW.minusSeconds(3600), null);
		RiderLocation atRestaurant = new RiderLocation(UUID.randomUUID(), 21.1458, 79.0882, NOW, 1);

		EtaEstimate estimate = calculator.calculate(order, atRestaurant, NOW);

		assertTrue(estimate.minutes() >= 0);
		assertEquals(EtaAvailability.AVAILABLE, estimate.availability());
	}

	private Order acceptedOrder() {
		Order order = new Order(customer, restaurant, BigDecimal.TEN, "INR", 22.1458, 80.0882, null);
		order.confirmPayment(NOW.minusSeconds(1));
		order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, NOW, null);
		return order;
	}

	private Order pickedUpOrder() {
		Order order = acceptedOrder();
		order.transitionTo(OrderStatus.READY, Role.RESTAURANT, NOW.minusSeconds(30), null);
		order.transitionTo(OrderStatus.PICKED_UP, Role.RIDER, NOW.minusSeconds(10), null);
		return order;
	}
}
