package com.acciora.auth.api.dto;

import com.acciora.auth.domain.Role;

import java.util.UUID;

public record MeResponse(
		UUID id,
		UUID actorId,
		String email,
		String displayName,
		Role role,
		boolean enabled) {
}
