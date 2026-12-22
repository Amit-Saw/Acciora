package com.acciora.dispatch.persistence;

import com.acciora.dispatch.domain.OfferStatus;
import com.acciora.dispatch.domain.RiderOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RiderOfferRepository extends JpaRepository<RiderOffer, UUID> {

	boolean existsByOrderIdAndStatus(UUID orderId, OfferStatus status);

	List<RiderOffer> findAllByRiderIdAndStatusOrderByCreatedAtAsc(UUID riderId, OfferStatus status);

}
