package com.acciora.order.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateOrderRequest(
		@NotNull UUID restaurantId,
		@NotNull @DecimalMin("0.0") @Digits(integer = 10, fraction = 2) BigDecimal total,
		@NotNull @DecimalMin("-90.0") @DecimalMax("90.0") Double deliveryLat,
		@NotNull @DecimalMin("-180.0") @DecimalMax("180.0") Double deliveryLng,
		@Size(max = 500) String deliveryAddress) {
}
