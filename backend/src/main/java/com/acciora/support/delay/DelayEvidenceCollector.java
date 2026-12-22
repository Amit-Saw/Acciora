package com.acciora.support.delay;

import com.acciora.dispatch.domain.AssignmentStatus;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.OfferStatus;
import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.rider.location.RiderLocationProperties;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.shared.error.ResourceNotFoundException;
import com.acciora.tracking.EtaCalculator;
import com.acciora.tracking.EtaProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class DelayEvidenceCollector {

	private final OrderRepository orders;

	private final RiderAssignmentRepository assignments;

	private final DispatchJobRepository jobs;

	private final RiderOfferRepository offers;

	private final RiderLocationStore locations;

	private final RiderLocationProperties locationProperties;

	private final EtaCalculator etaCalculator;

	private final EtaProperties etaProperties;

	private final Clock clock;

	public DelayEvidenceCollector(OrderRepository orders, RiderAssignmentRepository assignments,
			DispatchJobRepository jobs, RiderOfferRepository offers, RiderLocationStore locations,
			RiderLocationProperties locationProperties, EtaCalculator etaCalculator, EtaProperties etaProperties,
			Clock clock) {
		this.orders = orders;
		this.assignments = assignments;
		this.jobs = jobs;
		this.offers = offers;
		this.locations = locations;
		this.locationProperties = locationProperties;
		this.etaCalculator = etaCalculator;
		this.etaProperties = etaProperties;
		this.clock = clock;
	}

	public DelayEvidence collect(UUID orderId) {
		Order order = orders.findById(orderId).orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND",
				"The requested order does not exist."));
		Instant now = clock.instant();
		var assignment = assignments.findByOrderIdAndStatus(orderId, AssignmentStatus.ACTIVE);
		UUID riderId = assignment.map(active -> active.getRider().getId()).orElse(null);
		boolean riderOnline = riderId != null && locations.find(riderId)
				.map(location -> Duration.between(location.updatedAt(), now)
						.getSeconds() < locationProperties.offlineThresholdSeconds())
				.orElse(false);
		var job = jobs.findByOrderId(orderId);
		Instant pendingOfferExpiresAt = offers.findByOrderIdAndStatus(orderId, OfferStatus.PENDING)
				.map(RiderOffer::getExpiresAt).orElse(null);
		double expectedDeliveryMinutes = etaCalculator
				.travelMinutes(order.getPickupLatitude(), order.getPickupLongitude(),
						order.getDeliveryLatitude(), order.getDeliveryLongitude())
				+ etaProperties.pickupBufferMinutes();

		return new DelayEvidence(order.getStatus(), order.getPaymentStatus(), order.getCreatedAt(),
				order.getAcceptedAt(), order.getReadyAt(), order.getPickedUpAt(),
				assignment.map(RiderAssignment::getAssignedAt).orElse(null), riderOnline,
				pendingOfferExpiresAt, job.map(DispatchJob::getLastFailureReason).orElse(null),
				expectedDeliveryMinutes, now);
	}
}
