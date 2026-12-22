package com.acciora.dispatch;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "acciora.dispatch")
public record DispatchProperties(
		@DecimalMin("0.1") double radiusKm,
		@Min(1) int candidateLimit,
		@Min(1) long offerTtlSeconds) {
}
