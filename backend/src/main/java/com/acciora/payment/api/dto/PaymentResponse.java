package com.acciora.payment.api.dto;

import java.util.UUID;

public record PaymentResponse(String eventId, UUID orderId, String status, String paymentStatus,
		boolean duplicate) {
}
