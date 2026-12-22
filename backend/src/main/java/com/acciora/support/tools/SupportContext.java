package com.acciora.support.tools;

import com.acciora.auth.domain.Role;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/**
 * Immutable authorization context for a support request. It is resolved once
 * from the authenticated principal and never from model output.
 */
public record SupportContext(UUID userId, Role role, UUID actorId) {

	public static SupportContext from(Jwt jwt) {
		return new SupportContext(UUID.fromString(jwt.getSubject()),
				Role.valueOf(jwt.getClaimAsString("role")), UUID.fromString(jwt.getClaimAsString("actor_id")));
	}
}
