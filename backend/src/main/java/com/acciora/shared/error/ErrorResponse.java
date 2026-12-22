package com.acciora.shared.error;

import java.time.Instant;
import java.util.List;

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

	public static ErrorResponse of(int status, String code, String message, String path, String requestId) {
		return new ErrorResponse(Instant.now(), status, code, message, path, requestId, List.of());
	}

}
