package com.acciora.rider.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record RiderLocationRequest(
		@NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double lat,
		@NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double lng,
		Instant timestamp,
		@DecimalMin("0.0") @DecimalMax(value = "360.0", inclusive = false) Double heading,
		@DecimalMin("0.0") Double speedKmh) {
}
