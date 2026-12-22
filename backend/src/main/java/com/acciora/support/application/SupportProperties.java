package com.acciora.support.application;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "acciora.support")
public record SupportProperties(@Min(1) long aiTimeoutSeconds, @Min(1) int maxQuestionLength) {
}
