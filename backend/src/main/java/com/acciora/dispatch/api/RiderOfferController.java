package com.acciora.dispatch.api;

import com.acciora.dispatch.api.dto.RiderOffersResponse;
import com.acciora.dispatch.application.RiderOfferQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/riders")
public class RiderOfferController {

	private final RiderOfferQueryService offerQueryService;

	public RiderOfferController(RiderOfferQueryService offerQueryService) {
		this.offerQueryService = offerQueryService;
	}

	@GetMapping("/{id}/offers")
	@PreAuthorize("hasRole('RIDER')")
	public RiderOffersResponse offers(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
		return offerQueryService.actionableOffers(UUID.fromString(jwt.getSubject()), id);
	}
}
