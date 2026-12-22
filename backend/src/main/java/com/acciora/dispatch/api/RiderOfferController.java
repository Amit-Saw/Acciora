package com.acciora.dispatch.api;

import com.acciora.dispatch.api.dto.RiderOffersResponse;
import com.acciora.dispatch.api.dto.OfferAcceptanceResponse;
import com.acciora.dispatch.application.OfferAcceptanceService;
import com.acciora.dispatch.application.RiderOfferQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/riders")
public class RiderOfferController {

	private final RiderOfferQueryService offerQueryService;

	private final OfferAcceptanceService offerAcceptanceService;

	public RiderOfferController(RiderOfferQueryService offerQueryService,
			OfferAcceptanceService offerAcceptanceService) {
		this.offerQueryService = offerQueryService;
		this.offerAcceptanceService = offerAcceptanceService;
	}

	@GetMapping("/{id}/offers")
	@PreAuthorize("hasRole('RIDER')")
	public RiderOffersResponse offers(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
		return offerQueryService.actionableOffers(UUID.fromString(jwt.getSubject()), id);
	}

	@PostMapping("/{id}/offers/{offerId}/accept")
	@PreAuthorize("hasRole('RIDER')")
	public OfferAcceptanceResponse accept(@PathVariable UUID id, @PathVariable UUID offerId,
			@AuthenticationPrincipal Jwt jwt) {
		return offerAcceptanceService.accept(id, offerId, UUID.fromString(jwt.getSubject()));
	}
}
