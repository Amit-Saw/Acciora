package com.acciora.dispatch.application;

import com.acciora.dispatch.api.dto.RiderOfferSummary;
import com.acciora.dispatch.api.dto.RiderOffersResponse;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository.OwnedActionableOfferRow;
import com.acciora.shared.error.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
public class RiderOfferQueryService {

	private final RiderOfferRepository offers;

	private final Clock clock;

	public RiderOfferQueryService(RiderOfferRepository offers, Clock clock) {
		this.offers = offers;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public RiderOffersResponse actionableOffers(UUID userId, UUID riderId) {
		List<OwnedActionableOfferRow> rows = offers.findOwnedActionableOffers(userId, riderId, clock.instant());
		if (rows.isEmpty()) {
			throw new ResourceNotFoundException("RIDER_NOT_FOUND", "The requested rider does not exist.");
		}
		List<RiderOfferSummary> summaries = rows.stream()
				.filter(row -> row.getOfferId() != null)
				.map(this::summarize)
				.toList();
		return new RiderOffersResponse(summaries);
	}

	private RiderOfferSummary summarize(OwnedActionableOfferRow row) {
		return new RiderOfferSummary(row.getOfferId(), row.getOrderId(), row.getRestaurantId(),
				row.getOfferStatus().name(), row.getDistanceMeters(), row.getCreatedAt(), row.getExpiresAt(),
				new RiderOfferSummary.Pickup(row.getPickupLat(), row.getPickupLng()));
	}
}
