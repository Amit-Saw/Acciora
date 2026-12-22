package com.acciora.support.tools.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentStatusView(UUID orderId, String paymentStatus, BigDecimal orderTotal, String currency,
		Instant confirmedAt) {
}
