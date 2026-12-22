package com.acciora.payment.application;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "acciora.payment-webhook")
public record PaymentWebhookProperties(@NotBlank String secret, @Min(0) long toleranceSeconds) {

	@Override
	public String toString() {
		return "PaymentWebhookProperties[secret=REDACTED, toleranceSeconds=" + toleranceSeconds + "]";
	}
}
