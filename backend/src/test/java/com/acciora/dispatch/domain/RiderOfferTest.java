package com.acciora.dispatch.domain;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.customer.domain.Customer;
import com.acciora.order.domain.Order;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.rider.domain.Rider;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class RiderOfferTest {

	private final Order order = new Order(
			new Customer(new User("c@example.com", "hash", Role.CUSTOMER, true), "Customer"),
			new Restaurant(new User("r@example.com", "hash", Role.RESTAURANT, true), "Kitchen", 21.1, 79.1, null),
			BigDecimal.TEN, "INR", 21.2, 79.2, null);

	private final DispatchJob job = new DispatchJob(order);

	private final Rider rider = new Rider(new User("d@example.com", "hash", Role.RIDER, true), "Rider", 2);

	@Test
	void shouldStartPendingWithSnapshotOfJobOrder() {
		Instant now = Instant.now();
		RiderOffer offer = new RiderOffer(job, rider, 1, 850.0, now, now.plusSeconds(30));

		assertEquals(OfferStatus.PENDING, offer.getStatus());
		assertEquals(order.getId(), offer.getOrder().getId());
		assertEquals(1, offer.getAttemptNumber());
		assertEquals(850.0, offer.getDistanceMeters());
		assertNull(offer.getRespondedAt());
	}

	@Test
	void shouldRejectInvalidConstructionArguments() {
		Instant now = Instant.now();
		assertThrows(IllegalArgumentException.class, () -> new RiderOffer(job, rider, 0, 1.0, now, now.plusSeconds(30)));
		assertThrows(IllegalArgumentException.class, () -> new RiderOffer(job, rider, 1, -1.0, now, now.plusSeconds(30)));
		assertThrows(IllegalArgumentException.class, () -> new RiderOffer(job, rider, 1, 1.0, now, now));
	}

	@Test
	void shouldAcceptOnlyPendingOffers() {
		Instant now = Instant.now();
		RiderOffer offer = new RiderOffer(job, rider, 1, 1.0, now, now.plusSeconds(30));

		offer.markAccepted(now);

		assertEquals(OfferStatus.ACCEPTED, offer.getStatus());
		assertEquals(now, offer.getRespondedAt());
		assertThrows(IllegalStateException.class, () -> offer.markAccepted(now));
	}
}
