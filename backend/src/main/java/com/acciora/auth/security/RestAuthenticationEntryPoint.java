package com.acciora.auth.security;

import com.acciora.shared.error.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Locale;
import java.util.UUID;

@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

	private final ObjectMapper objectMapper;

	public RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) throws IOException {
		boolean missingToken = request.getHeader(HttpHeaders.AUTHORIZATION) == null;

		String code;
		String message;
		if (missingToken) {
			code = "AUTHENTICATION_REQUIRED";
			message = "Authentication is required to access this resource.";
		}
		else if (isExpired(authException)) {
			code = "TOKEN_EXPIRED";
			message = "The provided token has expired.";
		}
		else {
			code = "INVALID_TOKEN";
			message = "The provided token is invalid.";
		}

		response.setStatus(HttpStatus.UNAUTHORIZED.value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		objectMapper.writeValue(response.getOutputStream(), ErrorResponse.of(HttpStatus.UNAUTHORIZED.value(), code,
				message, request.getRequestURI(), UUID.randomUUID().toString()));
	}

	private boolean isExpired(Throwable throwable) {
		Throwable current = throwable;
		while (current != null) {
			String message = current.getMessage();
			if (message != null && message.toLowerCase(Locale.ROOT).contains("expired")) {
				return true;
			}
			current = current.getCause();
		}
		return false;
	}

}
