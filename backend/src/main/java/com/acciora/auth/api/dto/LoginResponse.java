package com.acciora.auth.api.dto;

public record LoginResponse(
		String accessToken,
		String tokenType,
		long expiresIn,
		UserSummary user) {
}
