package com.acciora.payment.api.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentWebhookEvent(String id, String type, PaymentData data) {

	public record PaymentData(UUID orderId, BigDecimal amount, String currency) {
	}
}
