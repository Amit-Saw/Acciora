package com.acciora.auth.application;

import com.acciora.auth.domain.User;
import com.acciora.auth.security.JwtProperties;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class TokenService {

	private final JwtEncoder jwtEncoder;
	private final JwtProperties properties;
	private final Clock clock;

	public TokenService(JwtEncoder jwtEncoder, JwtProperties properties, Clock clock) {
		this.jwtEncoder = jwtEncoder;
		this.properties = properties;
		this.clock = clock;
	}

	public String issue(User user, UUID actorId) {
		return issue(user, actorId, properties.expirationSeconds());
	}

	/**
	 * Issues a token with an explicit lifetime. Evaluation actors use this to
	 * outlive the complete workload; ordinary sessions keep the configured default.
	 */
	public String issue(User user, UUID actorId, long expirationSeconds) {
		Instant now = clock.instant();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(properties.issuer())
				.subject(user.getId().toString())
				.issuedAt(now)
				.expiresAt(now.plusSeconds(expirationSeconds))
				.id(UUID.randomUUID().toString())
				.claim("role", user.getRole().name())
				.claim("actor_id", actorId.toString())
				.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

		return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	public long expirationSeconds() {
		return properties.expirationSeconds();
	}

}
