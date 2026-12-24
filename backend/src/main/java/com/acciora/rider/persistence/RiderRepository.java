package com.acciora.rider.persistence;

import com.acciora.rider.domain.Rider;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RiderRepository extends JpaRepository<Rider, UUID> {

	Optional<Rider> findByUserId(UUID userId);

	boolean existsByIdAndUserId(UUID riderId, UUID userId);

	boolean existsByIdAndEnabledTrueAndUser_IdAndUser_EnabledTrue(UUID riderId, UUID userId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Rider r where r.id = :id")
	Optional<Rider> findByIdForUpdate(@Param("id") UUID id);

}
