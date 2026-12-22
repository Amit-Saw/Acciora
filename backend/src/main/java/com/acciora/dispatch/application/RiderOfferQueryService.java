package com.acciora.dispatch.application;

import com.acciora.dispatch.api.dto.RiderOfferSummary;
import com.acciora.dispatch.api.dto.RiderOffersResponse;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.shared.error.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

@Service
public class RiderOfferQueryService {

	private final RiderOfferRepository offers;

	private final RiderRepository riders;

	private final Clock clock;

	public RiderOfferQueryService(RiderOfferRepository offers, RiderRepository riders, Clock clock) {
		this.offers = offers;
		this.riders = riders;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public RiderOffersResponse actionableOffers(UUID userId, UUID riderId) {
		Rider rider = riders.findById(riderId)
				.orElseThrow(() -> new ResourceNotFoundException("RIDER_NOT_FOUND",
						"The requested rider does not exist."));
		if (!rider.getUser().getId().equals(userId)) {
			throw new ResourceNotFoundException("RIDER_NOT_FOUND", "The requested rider does not exist.");
		}

		return new RiderOffersResponse(offers.findActionableOffers(riderId, clock.instant()).stream()
				.map(this::summarize)
				.toList());
	}

	private RiderOfferSummary summarize(RiderOffer offer) {
		var order = offer.getOrder();
		return new RiderOfferSummary(offer.getId(), order.getId(), order.getRestaurant().getId(),
				offer.getStatus().name(), offer.getDistanceMeters(), offer.getCreatedAt(), offer.getExpiresAt(),
				new RiderOfferSummary.Pickup(order.getPickupLatitude(), order.getPickupLongitude()));
	}
}
