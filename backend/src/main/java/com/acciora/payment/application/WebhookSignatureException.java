package com.acciora.payment.application;

public class WebhookSignatureException extends RuntimeException {

	private final String code;

	public WebhookSignatureException(String code, String message) {
		super(message);
		this.code = code;
	}

	public String getCode() {
		return code;
	}
}
