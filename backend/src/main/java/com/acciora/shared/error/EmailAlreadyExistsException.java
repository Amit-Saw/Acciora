package com.acciora.shared.error;

public class EmailAlreadyExistsException extends RuntimeException {

	public EmailAlreadyExistsException() {
		super("An account with this email already exists.");
	}

}
