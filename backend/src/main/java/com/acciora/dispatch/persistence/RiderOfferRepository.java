package com.acciora.dispatch.persistence;

import com.acciora.dispatch.domain.OfferStatus;
import com.acciora.dispatch.domain.RiderOffer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RiderOfferRepository extends JpaRepository<RiderOffer, UUID> {

	boolean existsByOrderIdAndStatus(UUID orderId, OfferStatus status);

	long countByRiderIdAndStatusAndExpiresAtAfter(UUID riderId, OfferStatus status, Instant expiresAt);

	@Query("""
			select o.rider.id, count(o) from RiderOffer o
			where o.rider.id in :riderIds
			  and o.status = com.acciora.dispatch.domain.OfferStatus.PENDING
			  and o.expiresAt > :now
			group by o.rider.id
			""")
	List<Object[]> countPendingOffersByRiderIds(@Param("riderIds") Collection<UUID> riderIds,
			@Param("now") Instant now);

	interface OwnedActionableOfferRow {

		UUID getRiderId();

		UUID getOfferId();

		UUID getOrderId();

		UUID getRestaurantId();

		OfferStatus getOfferStatus();

		Double getDistanceMeters();

		Instant getCreatedAt();

		Instant getExpiresAt();

		Double getPickupLat();

		Double getPickupLng();

	}

	/**
	 * Combines rider ownership validation with actionable offer lookup in one query.
	 * Returns zero rows when the rider is missing or owned by another user; returns one
	 * row with a null offerId when the authorized rider has no actionable offers.
	 */
	@Query("""
			select r.id as riderId,
			       o.id as offerId,
			       ord.id as orderId,
			       ord.restaurant.id as restaurantId,
			       o.status as offerStatus,
			       o.distanceMeters as distanceMeters,
			       o.createdAt as createdAt,
			       o.expiresAt as expiresAt,
			       ord.pickupLatitude as pickupLat,
			       ord.pickupLongitude as pickupLng
			from Rider r
			left join RiderOffer o on o.rider.id = r.id
			     and o.status = com.acciora.dispatch.domain.OfferStatus.PENDING
			     and o.expiresAt > :now
			left join o.order ord
			where r.id = :riderId and r.user.id = :userId
			order by o.createdAt asc, o.id asc
			""")
	List<OwnedActionableOfferRow> findOwnedActionableOffers(@Param("userId") UUID userId,
			@Param("riderId") UUID riderId, @Param("now") Instant now);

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
