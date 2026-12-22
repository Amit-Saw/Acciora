package com.acciora.dispatch.application;

import com.acciora.auth.domain.Role;
import com.acciora.dispatch.api.dto.RiderAssignmentSummary;
import com.acciora.dispatch.api.dto.RiderAssignmentsResponse;
import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.shared.error.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class RiderAssignmentQueryService {

	private final RiderAssignmentRepository assignments;

	private final RiderRepository riders;

	public RiderAssignmentQueryService(RiderAssignmentRepository assignments, RiderRepository riders) {
		this.assignments = assignments;
		this.riders = riders;
	}

	@Transactional(readOnly = true)
	public RiderAssignmentsResponse list(UUID riderId, UUID userId, Role role, int page, int size) {
		if (role != Role.ADMIN) {
			Rider rider = riders.findById(riderId).orElseThrow(this::notFound);
			if (!rider.getUser().getId().equals(userId)) {
				throw notFound();
			}
		}
		Page<RiderAssignment> result = assignments.findAllByRiderId(riderId,
				PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "assignedAt")));

		return new RiderAssignmentsResponse(result.getContent().stream().map(this::summarize).toList(),
				result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
	}

	private RiderAssignmentSummary summarize(RiderAssignment assignment) {
		var order = assignment.getOrder();
		return new RiderAssignmentSummary(assignment.getId(), order.getId(), assignment.getStatus().name(),
				order.getStatus().name(), assignment.getAssignedAt(), assignment.getEndedAt(),
				new RiderAssignmentSummary.Pickup(order.getPickupLatitude(), order.getPickupLongitude()),
				new RiderAssignmentSummary.Delivery(order.getDeliveryLatitude(), order.getDeliveryLongitude()));
	}

	private ResourceNotFoundException notFound() {
		return new ResourceNotFoundException("RIDER_NOT_FOUND", "The requested rider does not exist.");
	}
}
