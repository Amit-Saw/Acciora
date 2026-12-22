package com.acciora.tracking;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "acciora.eta")
public record EtaProperties(
		@DecimalMin("1.0") double earthRadiusKm,
		@DecimalMin("1.0") double roadFactor,
		@DecimalMin("0.1") double averageSpeedKmh,
		@Min(0) long preparationMinutes,
		@Min(0) long pickupBufferMinutes) {
}
