package com.acciora.tracking;

import com.acciora.dispatch.domain.AssignmentStatus;
import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.order.application.OrderAccessPolicy;
import com.acciora.order.domain.Order;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.rider.location.RiderLocation;
import com.acciora.rider.location.RiderLocationProperties;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.shared.error.ResourceNotFoundException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class TrackingSnapshotService {

	private final OrderRepository orders;

	private final OrderAccessPolicy accessPolicy;

	private final RiderAssignmentRepository assignments;

	private final RiderLocationStore locations;

	private final RiderLocationProperties locationProperties;

	private final Clock clock;

	private final EtaCalculator etaCalculator;

	public TrackingSnapshotService(OrderRepository orders, OrderAccessPolicy accessPolicy,
			RiderAssignmentRepository assignments, RiderLocationStore locations,
			RiderLocationProperties locationProperties, Clock clock, EtaCalculator etaCalculator) {
		this.orders = orders;
		this.accessPolicy = accessPolicy;
		this.assignments = assignments;
		this.locations = locations;
		this.locationProperties = locationProperties;
		this.clock = clock;
		this.etaCalculator = etaCalculator;
	}

	public TrackingSnapshot authorizedSnapshot(UUID orderId, Jwt jwt) {
		Order order = orders.findById(orderId).orElseThrow(this::notFound);
		if (!accessPolicy.canAccess(order, jwt)) {
			throw notFound();
		}
		return snapshotOf(order);
	}

	public Optional<TrackingSnapshot> snapshotForOrder(UUID orderId) {
		return orders.findById(orderId).map(this::snapshotOf);
	}

	TrackingSnapshot snapshotOf(Order order) {
		Optional<RiderAssignment> assignment = assignments.findByOrderIdAndStatus(order.getId(),
				AssignmentStatus.ACTIVE);
		UUID riderId = assignment.map(active -> active.getRider().getId()).orElse(null);
		RiderLocation location = (riderId == null) ? null : locations.find(riderId).orElse(null);
		boolean online = location != null && Duration.between(location.updatedAt(), clock.instant())
				.getSeconds() < locationProperties.offlineThresholdSeconds();
		Instant now = clock.instant();
		EtaEstimate eta = etaCalculator.calculate(order, location, now);

		return new TrackingSnapshot(order.getId(), order.getStatus(), order.getPaymentStatus(), riderId,
				(location == null) ? null
						: new TrackingSnapshot.RiderPosition(location.latitude(), location.longitude(),
								location.updatedAt(), online, location.sequence()),
				eta.minutes(), eta.estimatedArrivalAt(), eta.availability().name(), order.getVersion(), now);
	}

	private ResourceNotFoundException notFound() {
		return new ResourceNotFoundException("ORDER_NOT_FOUND", "The requested order does not exist.");
	}
}
