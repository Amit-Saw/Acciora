package com.acciora.auth.security;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "acciora.jwt")
public record JwtProperties(
		@NotBlank @Size(min = 32) String secret,
		@NotBlank String issuer,
		@Min(60) long expirationSeconds) {
}
