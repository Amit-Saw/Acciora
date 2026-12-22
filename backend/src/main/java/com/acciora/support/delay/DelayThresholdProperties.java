package com.acciora.support.delay;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "acciora.delay")
public record DelayThresholdProperties(
		@Min(0) long paymentPendingMinutes,
		@Min(0) long acceptanceMinutes,
		@Min(0) long preparationMinutes,
		@Min(0) long assignmentMinutes,
		@Min(0) long pickupMinutes,
		@Min(0) long deliveryGraceMinutes) {
}
