package com.acciora.dispatch.persistence;

import com.acciora.dispatch.domain.AssignmentStatus;
import com.acciora.dispatch.domain.RiderAssignment;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface RiderAssignmentRepository extends JpaRepository<RiderAssignment, UUID> {

	boolean existsByOrderIdAndStatus(UUID orderId, AssignmentStatus status);

	/**
	 * Existence projection for access checks: loading the rider entity here would
	 * poison the persistence context before a later pessimistic rider lock and
	 * cause spurious optimistic-lock failures during concurrent capacity release.
	 */
	boolean existsByOrderIdAndStatusAndRiderUserId(UUID orderId, AssignmentStatus status, UUID userId);

	Optional<RiderAssignment> findByOfferId(UUID offerId);

	Optional<RiderAssignment> findByOrderIdAndStatus(UUID orderId, AssignmentStatus status);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from RiderAssignment a where a.order.id = :orderId and a.status = :status")
	Optional<RiderAssignment> findByOrderIdAndStatusForUpdate(@Param("orderId") UUID orderId,
			@Param("status") AssignmentStatus status);

	Page<RiderAssignment> findAllByRiderId(UUID riderId, Pageable pageable);

	List<RiderAssignment> findAllByRiderIdAndStatus(UUID riderId, AssignmentStatus status);

}
