package com.acciora.dispatch.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "acciora.dispatch.enabled", havingValue = "true", matchIfMissing = true)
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
