package com.acciora.infrastructure.messaging;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "acciora.outbox")
public record OutboxProperties(
		@NotBlank String streamKey,
		@NotBlank String trackingChannel,
		@Min(1) int batchSize,
		@Min(1) long leaseSeconds,
		@Min(1) long maxRetrySeconds) {
}
