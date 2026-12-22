package com.acciora.shared.error;

public class MalformedRequestException extends RuntimeException {

	public MalformedRequestException(String message) {
		super(message);
	}
}
