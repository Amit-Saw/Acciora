package com.acciora.dispatch.persistence;

import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.domain.AssignmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RiderAssignmentRepository extends JpaRepository<RiderAssignment, UUID> {

	boolean existsByOrderIdAndStatus(UUID orderId, AssignmentStatus status);

	Optional<RiderAssignment> findByOfferId(UUID offerId);

}
