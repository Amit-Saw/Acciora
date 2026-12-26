package com.acciora.dispatch.application;

import com.acciora.dispatch.DispatchProperties;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.OfferStatus;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.rider.application.RiderEligibilityService;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.location.NearbyRider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.shared.error.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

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

	private final TransactionTemplate transactions;

	public DispatchAssignmentService(OrderRepository orders, DispatchJobRepository jobs,
			RiderOfferRepository offers, RiderRepository riders, RiderEligibilityService eligibility,
			DispatchJobStore store, DispatchProperties properties, Clock clock, TransactionTemplate transactions) {
		this.orders = orders;
		this.jobs = jobs;
		this.offers = offers;
		this.riders = riders;
		this.eligibility = eligibility;
		this.store = store;
		this.properties = properties;
		this.clock = clock;
		this.transactions = transactions;
	}

	/**
	 * Creates at most one actionable offer for the job, choosing the nearest
	 * eligible rider that has not been attempted in this dispatch cycle.
	 *
	 * @return true when an offer exists for the order afterwards
	 */
	public boolean createOffer(UUID orderId, UUID dispatchJobId, UUID leaseToken) {
		Order order = orders.findById(orderId)
				.orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND",
						"The requested order does not exist."));
		if (!isDispatchable(order)) {
			return false;
		}
		if (offers.existsByOrderIdAndStatus(orderId, OfferStatus.PENDING)) {
			return true; // a concurrent attempt already created the actionable offer
		}
		List<NearbyRider> candidates = eligibility.eligibleNearbyRiders(order.getPickupLatitude(),
				order.getPickupLongitude(), properties.radiusKm(), properties.candidateLimit());
		Set<UUID> attempted = Set.copyOf(store.attemptedRiderIds(dispatchJobId));
		// Do not stack offers on a rider who already has a pending one: pending
		// offers do not consume capacity, so the nearest rider would otherwise
		// accumulate offers faster than they can be actioned and they expire.
		Set<UUID> ridersWithPendingOffers = Set.copyOf(offers.findRiderIdsWithPendingOffer(
				candidates.stream().map(NearbyRider::riderId).toList(), clock.instant()));
		Optional<NearbyRider> candidate = candidates.stream()
				.filter(c -> !attempted.contains(c.riderId()))
				.filter(c -> !ridersWithPendingOffers.contains(c.riderId()))
				.findFirst();
		if (candidate.isEmpty()) {
			return false;
		}
		NearbyRider selected = candidate.get();
		return transactions.execute(status -> createOfferInTransaction(orderId, dispatchJobId, leaseToken, selected));
	}

	private boolean createOfferInTransaction(UUID orderId, UUID dispatchJobId, UUID leaseToken,
			NearbyRider candidate) {
		Order order = orders.findById(orderId)
				.orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND",
						"The requested order does not exist."));
		if (!isDispatchable(order)) {
			return false;
		}
		DispatchJob job = jobs.findByIdForUpdate(dispatchJobId)
				.orElseThrow(() -> new IllegalStateException("Dispatch job is missing."));
		if (!job.getOrder().getId().equals(orderId)) {
			throw new IllegalStateException("Dispatch job does not belong to the requested order.");
		}
		if (offers.existsByOrderIdAndStatus(orderId, OfferStatus.PENDING)) {
			return true;
		}
		Rider rider = riders.findById(candidate.riderId())
				.orElseThrow(() -> new IllegalStateException("Eligible rider is missing."));
		// Revalidate durable eligibility after the Redis read.
		if (!rider.isEnabled() || !rider.isAvailable() || rider.getActiveAssignments() >= rider.getCapacity()) {
			return false;
		}
		Instant now = clock.instant();
		if (offers.existsByRiderIdAndStatusAndExpiresAtAfter(candidate.riderId(), OfferStatus.PENDING, now)) {
			return false; // rider gained a pending offer concurrently; job retries later
		}
		int attemptNumber = store.nextAttemptNumber(dispatchJobId);
		offers.saveAndFlush(new RiderOffer(job, rider, attemptNumber, candidate.distanceMeters(), now,
				now.plusSeconds(properties.offerTtlSeconds())));
		if (!store.markOfferPending(dispatchJobId, leaseToken, now)) {
			// Roll back the offer if another worker took over or this lease expired.
			throw new IllegalStateException("Dispatch lease is no longer valid");
		}

		return true;
	}

	private static boolean isDispatchable(Order order) {
		// Dispatch only verified paid orders accepted or marked ready by the restaurant.
		return order.getPaymentStatus() == PaymentStatus.PAID
				&& (order.getStatus() == OrderStatus.ACCEPTED || order.getStatus() == OrderStatus.READY);
	}
}
