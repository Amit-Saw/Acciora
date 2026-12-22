package com.acciora.auth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Browser origins allowed to call the API cross-origin. Empty by default, which
 * keeps CORS disabled unless a deployment explicitly configures origins.
 */
@ConfigurationProperties(prefix = "acciora.cors")
public record CorsProperties(List<String> allowedOrigins) {

	public CorsProperties {
		allowedOrigins = (allowedOrigins == null) ? List.of()
				: allowedOrigins.stream().map(String::trim).filter(origin -> !origin.isEmpty()).toList();
	}
}
