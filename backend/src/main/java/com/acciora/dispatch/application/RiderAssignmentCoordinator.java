package com.acciora.dispatch.application;

import com.acciora.dispatch.domain.AssignmentStatus;
import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.order.application.RiderAssignmentPort;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Component
public class RiderAssignmentCoordinator implements RiderAssignmentPort {

	private final RiderAssignmentRepository assignments;

	private final RiderRepository riders;

	private final Clock clock;

	public RiderAssignmentCoordinator(RiderAssignmentRepository assignments, RiderRepository riders,
			Clock clock) {
		this.assignments = assignments;
		this.riders = riders;
		this.clock = clock;
	}

	@Override
	public boolean isAssignedRider(UUID orderId, UUID userId) {
		return assignments.findByOrderIdAndStatus(orderId, AssignmentStatus.ACTIVE)
				.map(assignment -> assignment.getRider().getUser().getId().equals(userId))
				.orElse(false);
	}

	@Override
	public void terminateOnCompletion(UUID orderId) {
		terminate(orderId, AssignmentStatus.COMPLETED, "ORDER_DELIVERED");
	}

	@Override
	public void terminateOnCancellation(UUID orderId) {
		terminate(orderId, AssignmentStatus.CANCELLED, "ORDER_CANCELLED");
	}

	/**
	 * Releases capacity exactly once: only an ACTIVE assignment is terminated,
	 * and the rider counter is decremented inside the same transaction.
	 */
	private void terminate(UUID orderId, AssignmentStatus terminalStatus, String reason) {
		Optional<RiderAssignment> active = assignments
				.findByOrderIdAndStatusForUpdate(orderId, AssignmentStatus.ACTIVE);
		if (active.isEmpty()) {
			return;
		}
		RiderAssignment assignment = active.get();
		Rider rider = riders.findByIdForUpdate(assignment.getRider().getId())
				.orElseThrow(() -> new IllegalStateException("Assigned rider is missing."));
		Instant now = clock.instant();
		assignment.terminate(terminalStatus, reason, now);
		rider.releaseCapacity();
	}
}
