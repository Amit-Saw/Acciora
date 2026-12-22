package com.acciora.shared.error;

import java.util.List;

public class InvalidRequestException extends RuntimeException {

	private final List<ErrorResponse.Detail> details;

	public InvalidRequestException(String message, List<ErrorResponse.Detail> details) {
		super(message);
		this.details = details;
	}

	public List<ErrorResponse.Detail> getDetails() {
		return details;
	}

}
