package com.acciora.rider.location;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "acciora.rider-location")
public record RiderLocationProperties(@NotBlank String keyPrefix, @Min(1) long offlineThresholdSeconds) {
}
