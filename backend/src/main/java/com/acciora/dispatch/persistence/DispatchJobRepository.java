package com.acciora.dispatch.persistence;

import com.acciora.dispatch.domain.DispatchJob;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface DispatchJobRepository extends JpaRepository<DispatchJob, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select j from DispatchJob j where j.id = :id")
	Optional<DispatchJob> findByIdForUpdate(@Param("id") UUID id);

	Optional<DispatchJob> findByOrderId(UUID orderId);

}
