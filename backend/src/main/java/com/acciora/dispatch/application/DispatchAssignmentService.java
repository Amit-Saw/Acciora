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
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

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
		List<NearbyRider> unattemptedCandidates = candidates.stream()
				.filter(candidate -> !attempted.contains(candidate.riderId())).toList();
		if (unattemptedCandidates.isEmpty()) {
			return false;
		}
		Instant now = clock.instant();
		Map<UUID, Rider> riderSnapshots = riders.findAllById(
				unattemptedCandidates.stream().map(NearbyRider::riderId).distinct().toList()).stream()
				.collect(Collectors.toMap(Rider::getId, Function.identity()));
		if (riderSnapshots.isEmpty()) {
			return false;
		}
		Map<UUID, Long> pendingReservations = offers.countPendingOffersByRiderIds(
				riderSnapshots.keySet(), now).stream()
				.collect(Collectors.toMap(row -> (UUID) row[0], row -> ((Number) row[1]).longValue()));
		Optional<NearbyRider> candidate = unattemptedCandidates.stream().filter(nearby -> {
			Rider rider = riderSnapshots.get(nearby.riderId());
			return rider != null && rider.isEnabled() && rider.isAvailable()
					&& rider.getActiveAssignments() + pendingReservations.getOrDefault(nearby.riderId(), 0L)
							< rider.getCapacity();
		}).findFirst();
		if (candidate.isEmpty()) {
			return false;
		}
		return transactions.execute(status -> createOfferInTransaction(orderId, dispatchJobId, leaseToken,
				candidate.get()));
	}

	private boolean createOfferInTransaction(UUID orderId, UUID dispatchJobId, UUID leaseToken,
			NearbyRider candidate) {
		Order order = orders.findByIdForUpdate(orderId)
				.orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND",
						"The requested order does not exist."));
		if (!isDispatchable(order)) {
			return false;
		}
		if (offers.existsByOrderIdAndStatus(orderId, OfferStatus.PENDING)) {
			return true;
		}
		Instant now = clock.instant();
		Rider rider = riders.findByIdForUpdate(candidate.riderId())
				.orElseThrow(() -> new IllegalStateException("Eligible rider is missing."));
		long reserved = rider.getActiveAssignments()
				+ offers.countByRiderIdAndStatusAndExpiresAtAfter(candidate.riderId(), OfferStatus.PENDING, now);
		if (!rider.isEnabled() || !rider.isAvailable() || reserved >= rider.getCapacity()) {
			return false;
		}
		DispatchJob job = jobs.findByIdForUpdate(dispatchJobId)
				.orElseThrow(() -> new IllegalStateException("Dispatch job is missing."));
		if (!job.getOrder().getId().equals(orderId)) {
			throw new IllegalStateException("Dispatch job does not belong to the requested order.");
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
