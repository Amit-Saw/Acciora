package com.acciora.support.tools.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DelayedOrderSummary(UUID orderId, String status, String primaryReason,
		List<String> supportingReasons, Instant evaluatedAt) {
}
