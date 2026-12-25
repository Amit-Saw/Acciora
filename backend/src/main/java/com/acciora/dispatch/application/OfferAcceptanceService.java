package com.acciora.dispatch.application;

import com.acciora.dispatch.api.dto.OfferAcceptanceResponse;
import com.acciora.dispatch.domain.AssignmentStatus;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.OfferStatus;
import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.infrastructure.messaging.OutboxEventWriter;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.location.RiderLocation;
import com.acciora.rider.location.RiderLocationProperties;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.shared.error.BusinessConflictException;
import com.acciora.shared.error.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class OfferAcceptanceService {

	private final OrderRepository orders;

	private final RiderRepository riders;

	private final DispatchJobRepository jobs;

	private final RiderOfferRepository offers;

	private final RiderAssignmentRepository assignments;

	private final RiderLocationStore locations;

	private final RiderLocationProperties locationProperties;

	private final OutboxEventWriter outbox;

	private final JdbcTemplate jdbc;

	private final Clock clock;

	public OfferAcceptanceService(OrderRepository orders, RiderRepository riders, DispatchJobRepository jobs,
			RiderOfferRepository offers, RiderAssignmentRepository assignments, RiderLocationStore locations,
			RiderLocationProperties locationProperties, OutboxEventWriter outbox, JdbcTemplate jdbc, Clock clock) {
		this.orders = orders;
		this.riders = riders;
		this.jobs = jobs;
		this.offers = offers;
		this.assignments = assignments;
		this.locations = locations;
		this.locationProperties = locationProperties;
		this.outbox = outbox;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	/**
	 * Accepts an offer atomically. Locks are acquired in the canonical order
	 * (order, rider, dispatch job, offer) and every condition is revalidated with a
	 * fresh time reading after the locks, so a late acceptance can never win
	 * against expiration, cancellation or a competing assignment.
	 */
	@Transactional
	public OfferAcceptanceResponse accept(UUID riderId, UUID offerId, UUID userId) {
		jdbc.execute("SELECT set_config('lock_timeout', '5s', true), set_config('statement_timeout', '10s', true)");

		// Projection only: nothing is put in the persistence context before the
		// locks, so the locked reads below always see committed state.
		var reference = offers.findReferenceById(offerId).orElseThrow(this::offerNotFound);
		if (!reference.getRiderId().equals(riderId)) {
			throw offerNotFound();
		}
		UUID orderId = reference.getOrderId();
		UUID jobId = reference.getJobId();

		Order order = orders.findByIdForUpdate(orderId).orElseThrow(this::orderNotFound);
		Rider rider = riders.findByIdForUpdate(riderId).orElseThrow(this::riderNotFound);
		if (!rider.getUser().getId().equals(userId)) {
			throw offerNotFound();
		}
		DispatchJob job = jobs.findByIdForUpdate(jobId)
				.orElseThrow(() -> new IllegalStateException("Dispatch job is missing."));
		RiderOffer offer = offers.findByIdForUpdate(offerId).orElseThrow(this::offerNotFound);

		if (offer.getStatus() == OfferStatus.ACCEPTED) {
			return replay(offer, rider);
		}
		// Fresh time after lock acquisition: a lock wait must not extend an offer.
		Instant now = clock.instant();
		if (offer.getStatus() != OfferStatus.PENDING) {
			throw new BusinessConflictException("OFFER_NOT_PENDING", "The offer is no longer pending.");
		}
		if (!now.isBefore(offer.getExpiresAt())) {
			throw new BusinessConflictException("OFFER_EXPIRED", "The offer has expired.");
		}
		if (order.getStatus() != OrderStatus.ACCEPTED && order.getStatus() != OrderStatus.READY) {
			throw new BusinessConflictException("ORDER_NOT_ASSIGNABLE", "The order is not assignable.");
		}
		if (assignments.existsByOrderIdAndStatus(orderId, AssignmentStatus.ACTIVE)) {
			throw new BusinessConflictException("ORDER_ALREADY_ASSIGNED",
					"The order already has an active rider.");
		}
		if (!rider.isEnabled() || !rider.isAvailable()) {
			throw new BusinessConflictException("RIDER_UNAVAILABLE", "The rider is not available.");
		}
		verifyFreshness(rider, now);
		rider.consumeCapacity();

		offer.markAccepted(now);
		RiderAssignment assignment = assignments.save(new RiderAssignment(order, rider, offer, now));
		job.markAssigned(now);
		outbox.riderAssigned(orderId, assignment.getId(), rider.getId(), now);

		return response(offer, rider, assignment);
	}

	private void verifyFreshness(Rider rider, Instant now) {
		RiderLocation location = locations.find(rider.getId())
				.orElseThrow(() -> new BusinessConflictException("RIDER_OFFLINE",
						"The rider location is not available."));
		if (Duration.between(location.updatedAt(), now).getSeconds() >= locationProperties
				.offlineThresholdSeconds()) {
			throw new BusinessConflictException("RIDER_OFFLINE", "The rider location is stale.");
		}
	}

	private OfferAcceptanceResponse replay(RiderOffer offer, Rider rider) {
		RiderAssignment assignment = assignments.findByOfferId(offer.getId())
				.orElseThrow(() -> new IllegalStateException("Accepted offer has no assignment."));

		return response(offer, rider, assignment);
	}

	private OfferAcceptanceResponse response(RiderOffer offer, Rider rider, RiderAssignment assignment) {
		return new OfferAcceptanceResponse(offer.getId(), offer.getOrder().getId(), rider.getId(),
				assignment.getId(), "ACCEPTED", assignment.getStatus().name(), assignment.getAssignedAt(),
				rider.getCapacity(), rider.getActiveAssignments(),
				rider.getCapacity() - rider.getActiveAssignments());
	}

	private ResourceNotFoundException offerNotFound() {
		return new ResourceNotFoundException("OFFER_NOT_FOUND", "The requested offer does not exist.");
	}

	private ResourceNotFoundException orderNotFound() {
		return new ResourceNotFoundException("ORDER_NOT_FOUND", "The requested order does not exist.");
	}

	private ResourceNotFoundException riderNotFound() {
		return new ResourceNotFoundException("RIDER_NOT_FOUND", "The requested rider does not exist.");
	}
}
