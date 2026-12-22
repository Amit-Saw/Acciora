package com.acciora.shared.error;

import com.acciora.shared.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ErrorResponse(
		Instant timestamp,
		int status,
		String code,
		String message,
		String path,
		String requestId,
		List<Detail> details) {

	public record Detail(String field, String message) {
	}

	public static ErrorResponse of(HttpServletRequest request, int status, String code, String message,
			List<Detail> details) {
		return new ErrorResponse(Instant.now(), status, code, message, request.getRequestURI(), requestId(request),
				details);
	}

	public static ErrorResponse of(HttpServletRequest request, int status, String code, String message) {
		return of(request, status, code, message, List.of());
	}

	private static String requestId(HttpServletRequest request) {
		Object attribute = request.getAttribute(RequestIdFilter.REQUEST_ID_ATTRIBUTE);
		return (attribute != null) ? attribute.toString() : UUID.randomUUID().toString();
	}

}
