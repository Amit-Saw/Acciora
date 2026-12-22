package com.acciora.tracking;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "acciora.tracking")
public record TrackingProperties(@Min(1) long heartbeatIntervalMs, @Min(1) long timeoutSeconds,
		@Min(1) int maxSubscribersPerOrder) {
}
