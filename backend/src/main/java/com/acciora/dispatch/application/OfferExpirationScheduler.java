package com.acciora.dispatch.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OfferExpirationScheduler {

	private final OfferExpirationService expirationService;

	public OfferExpirationScheduler(OfferExpirationService expirationService) {
		this.expirationService = expirationService;
	}

	@Scheduled(fixedDelayString = "${acciora.dispatch.expiration-interval-ms:500}")
	public void expireOffers() {
		expirationService.expireDueOffers();
	}
}
