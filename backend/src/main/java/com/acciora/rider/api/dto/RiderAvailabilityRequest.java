package com.acciora.rider.api.dto;

import jakarta.validation.constraints.NotNull;

public record RiderAvailabilityRequest(@NotNull Boolean available) {
}
