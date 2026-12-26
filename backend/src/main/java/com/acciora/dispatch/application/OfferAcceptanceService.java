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
import com.acciora.shared.web.RequestIdFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class OfferAcceptanceService {

	private static final Logger log = LoggerFactory.getLogger(OfferAcceptanceService.class);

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
		long transactionStarted = System.nanoTime();
		long referenceMs = 0;
		long orderLockMs = 0;
		long riderLockMs = 0;
		long jobLockMs = 0;
		long offerLockMs = 0;
		jdbc.execute("SELECT set_config('lock_timeout', '5s', true), set_config('statement_timeout', '10s', true)");

		// Projection only: nothing is put in the persistence context before the
		// locks, so the locked reads below always see committed state.
		long phaseStarted = System.nanoTime();
		var reference = offers.findReferenceById(offerId).orElseThrow(this::offerNotFound);
		referenceMs = elapsedMs(phaseStarted);
		if (!reference.getRiderId().equals(riderId)) {
			throw offerNotFound();
		}
		UUID orderId = reference.getOrderId();
		UUID jobId = reference.getJobId();

		phaseStarted = System.nanoTime();
		Order order = orders.findByIdForUpdate(orderId).orElseThrow(this::orderNotFound);
		orderLockMs = elapsedMs(phaseStarted);
		phaseStarted = System.nanoTime();
		Rider rider = riders.findByIdForUpdate(riderId).orElseThrow(this::riderNotFound);
		riderLockMs = elapsedMs(phaseStarted);
		if (!rider.getUser().getId().equals(userId)) {
			throw offerNotFound();
		}
		phaseStarted = System.nanoTime();
		DispatchJob job = jobs.findByIdForUpdate(jobId)
				.orElseThrow(() -> new IllegalStateException("Dispatch job is missing."));
		jobLockMs = elapsedMs(phaseStarted);
		phaseStarted = System.nanoTime();
		RiderOffer offer = offers.findByIdForUpdate(offerId).orElseThrow(this::offerNotFound);
		offerLockMs = elapsedMs(phaseStarted);

		if (offer.getStatus() == OfferStatus.ACCEPTED) {
			return replay(offer, rider);
		}
		// Fresh time after lock acquisition: a lock wait must not extend an offer.
		Instant now = clock.instant();
		if (offer.getStatus() != OfferStatus.PENDING) {
			throw conflict("OFFER_NOT_PENDING", "The offer is no longer pending.", offerId, transactionStarted,
					referenceMs, orderLockMs, riderLockMs, jobLockMs, offerLockMs, "offer-status");
		}
		if (!now.isBefore(offer.getExpiresAt())) {
			throw conflict("OFFER_EXPIRED", "The offer has expired.", offerId, transactionStarted, referenceMs,
					orderLockMs, riderLockMs, jobLockMs, offerLockMs, "offer-expiry");
		}
		if (order.getStatus() != OrderStatus.ACCEPTED && order.getStatus() != OrderStatus.READY) {
			throw conflict("ORDER_NOT_ASSIGNABLE", "The order is not assignable.", offerId, transactionStarted,
					referenceMs, orderLockMs, riderLockMs, jobLockMs, offerLockMs, "order-status");
		}
		if (assignments.existsByOrderIdAndStatus(orderId, AssignmentStatus.ACTIVE)) {
			throw conflict("ORDER_ALREADY_ASSIGNED", "The order already has an active rider.", offerId,
					transactionStarted, referenceMs, orderLockMs, riderLockMs, jobLockMs, offerLockMs,
					"active-assignment");
		}
		if (!rider.isEnabled() || !rider.isAvailable()) {
			throw conflict("RIDER_UNAVAILABLE", "The rider is not available.", offerId, transactionStarted,
					referenceMs, orderLockMs, riderLockMs, jobLockMs, offerLockMs, "rider-state");
		}
		if (rider.getActiveAssignments() >= rider.getCapacity()) {
			throw conflict("RIDER_CAPACITY_EXCEEDED", "The rider has no remaining capacity.", offerId,
					transactionStarted, referenceMs, orderLockMs, riderLockMs, jobLockMs, offerLockMs,
					"rider-capacity");
		}
		verifyFreshness(rider, now, offerId, transactionStarted, referenceMs, orderLockMs, riderLockMs,
				jobLockMs, offerLockMs);
		rider.consumeCapacity();

		offer.markAccepted(now);
		RiderAssignment assignment = assignments.save(new RiderAssignment(order, rider, offer, now));
		job.markAssigned(now);
		outbox.riderAssigned(orderId, assignment.getId(), rider.getId(), now);

		return response(offer, rider, assignment);
	}

	private void verifyFreshness(Rider rider, Instant now, UUID offerId, long transactionStarted, long referenceMs,
			long orderLockMs, long riderLockMs, long jobLockMs, long offerLockMs) {
		RiderLocation location = locations.find(rider.getId())
				.orElseThrow(() -> conflict("RIDER_OFFLINE", "The rider location is not available.", offerId,
						transactionStarted, referenceMs, orderLockMs, riderLockMs, jobLockMs, offerLockMs,
						"location-missing"));
		if (Duration.between(location.updatedAt(), now).getSeconds() >= locationProperties
				.offlineThresholdSeconds()) {
			throw conflict("RIDER_OFFLINE", "The rider location is stale.", offerId, transactionStarted, referenceMs,
					orderLockMs, riderLockMs, jobLockMs, offerLockMs, "location-stale");
		}
	}

	private BusinessConflictException conflict(String code, String message, UUID offerId, long transactionStarted,
			long referenceMs, long orderLockMs, long riderLockMs, long jobLockMs, long offerLockMs, String phase) {
		log.warn("OFFER_ACCEPTANCE_CONFLICT code={} requestId={} offerId={} elapsedBeforeConflictMs={} referenceMs={}"
				+ " orderLockMs={} riderLockMs={} jobLockMs={} offerLockMs={} phase={}", code,
				MDC.get(RequestIdFilter.REQUEST_ID_ATTRIBUTE), offerId, elapsedMs(transactionStarted), referenceMs,
				orderLockMs, riderLockMs, jobLockMs, offerLockMs, phase);
		return new BusinessConflictException(code, message);
	}

	private static long elapsedMs(long startedNanos) {
		return Duration.ofNanos(System.nanoTime() - startedNanos).toMillis();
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
