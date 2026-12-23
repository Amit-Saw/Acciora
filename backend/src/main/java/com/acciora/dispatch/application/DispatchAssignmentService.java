package com.acciora.dispatch.application;

import com.acciora.dispatch.DispatchProperties;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.OfferStatus;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.rider.application.RiderEligibilityService;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.location.NearbyRider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.shared.error.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class DispatchAssignmentService {

	private final OrderRepository orders;

	private final DispatchJobRepository jobs;

	private final RiderOfferRepository offers;

	private final RiderRepository riders;

	private final RiderEligibilityService eligibility;

	private final DispatchJobStore store;

	private final DispatchProperties properties;

	private final Clock clock;

	public DispatchAssignmentService(OrderRepository orders, DispatchJobRepository jobs,
			RiderOfferRepository offers, RiderRepository riders, RiderEligibilityService eligibility,
			DispatchJobStore store, DispatchProperties properties, Clock clock) {
		this.orders = orders;
		this.jobs = jobs;
		this.offers = offers;
		this.riders = riders;
		this.eligibility = eligibility;
		this.store = store;
		this.properties = properties;
		this.clock = clock;
	}

	/**
	 * Creates at most one actionable offer for the job, choosing the nearest
	 * eligible rider that has not been attempted in this dispatch cycle.
	 *
	 * @return true when an offer exists for the order afterwards
	 */
	@Transactional
	public boolean createOffer(UUID orderId, UUID dispatchJobId, UUID leaseToken) {
		Order order = orders.findById(orderId)
				.orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND",
						"The requested order does not exist."));
		// M4.2: dispatch only for verified paid orders that the restaurant accepted.
		if (order.getPaymentStatus() != com.acciora.order.domain.PaymentStatus.PAID
				|| (order.getStatus() != OrderStatus.ACCEPTED && order.getStatus() != OrderStatus.READY)) {
			return false;
		}
		DispatchJob job = jobs.findById(dispatchJobId)
				.orElseThrow(() -> new IllegalStateException("Dispatch job is missing."));
		if (offers.existsByOrderIdAndStatus(orderId, OfferStatus.PENDING)) {
			return true; // a concurrent attempt already created the actionable offer
		}
		Restaurant restaurant = order.getRestaurant();
		List<NearbyRider> candidates = eligibility.eligibleNearbyRiders(order.getPickupLatitude(),
				order.getPickupLongitude(), properties.radiusKm(), properties.candidateLimit());
		Set<UUID> attempted = Set.copyOf(store.attemptedRiderIds(dispatchJobId));
		Optional<NearbyRider> candidate = candidates.stream()
				.filter(c -> !attempted.contains(c.riderId()))
				.findFirst();
		if (candidate.isEmpty()) {
			return false;
		}
		Rider rider = riders.findById(candidate.get().riderId())
				.orElseThrow(() -> new IllegalStateException("Eligible rider is missing."));
		// Revalidate durable eligibility after the Redis read.
		if (!rider.isEnabled() || !rider.isAvailable() || rider.getActiveAssignments() >= rider.getCapacity()) {
			return false;
		}
		Instant now = clock.instant();
		int attemptNumber = store.nextAttemptNumber(dispatchJobId);
		offers.saveAndFlush(new RiderOffer(job, rider, attemptNumber, candidate.get().distanceMeters(), now,
				now.plusSeconds(properties.offerTtlSeconds())));
		if (!store.markOfferPending(dispatchJobId, leaseToken, now)) {
			// Roll back the offer if another worker took over or this lease expired.
			throw new IllegalStateException("Dispatch lease is no longer valid");
		}

		return true;
	}
}
