package com.acciora.dispatch.persistence;

import com.acciora.dispatch.domain.OfferStatus;
import com.acciora.dispatch.domain.RiderOffer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RiderOfferRepository extends JpaRepository<RiderOffer, UUID> {

	boolean existsByOrderIdAndStatus(UUID orderId, OfferStatus status);

	@Query("""
			select o from RiderOffer o
			join fetch o.order
			where o.rider.id = :riderId
			  and o.status = com.acciora.dispatch.domain.OfferStatus.PENDING
			  and o.expiresAt > :now
			order by o.createdAt asc, o.id asc
			""")
	List<RiderOffer> findActionableOffers(@Param("riderId") UUID riderId, @Param("now") Instant now);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select o from RiderOffer o where o.id = :id")
	Optional<RiderOffer> findByIdForUpdate(@Param("id") UUID id);

	Optional<RiderOffer> findByOrderIdAndStatus(UUID orderId, OfferStatus status);

	interface OfferReference {

		UUID getRiderId();

		UUID getOrderId();

		UUID getJobId();

	}

	@Query("""
			select o.rider.id as riderId, o.order.id as orderId, o.dispatchJob.id as jobId
			from RiderOffer o where o.id = :id
			""")
	Optional<OfferReference> findReferenceById(@Param("id") UUID id);

}
