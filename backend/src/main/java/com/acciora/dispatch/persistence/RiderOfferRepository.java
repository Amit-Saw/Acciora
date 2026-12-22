package com.acciora.dispatch.persistence;

import com.acciora.dispatch.domain.OfferStatus;
import com.acciora.dispatch.domain.RiderOffer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface RiderOfferRepository extends JpaRepository<RiderOffer, UUID> {

	boolean existsByOrderIdAndStatus(UUID orderId, OfferStatus status);

	@Query("""
			select o from RiderOffer o
			where o.rider.id = :riderId
			  and o.status = com.acciora.dispatch.domain.OfferStatus.PENDING
			  and o.expiresAt > :now
			order by o.createdAt asc, o.id asc
			""")
	List<RiderOffer> findActionableOffers(@Param("riderId") UUID riderId, @Param("now") Instant now);

}
