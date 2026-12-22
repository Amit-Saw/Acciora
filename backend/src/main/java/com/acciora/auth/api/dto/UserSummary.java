package com.acciora.auth.api.dto;

import com.acciora.auth.domain.Role;

import java.util.UUID;

public record UserSummary(
		UUID id,
		UUID actorId,
		String displayName,
		Role role) {
}
