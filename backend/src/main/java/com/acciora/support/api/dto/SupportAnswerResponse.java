package com.acciora.support.api.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SupportAnswerResponse(String answer, UUID orderId, String source, FactsView facts, DelayView delay,
		List<String> toolsUsed, Instant generatedAt) {

	public record FactsView(String orderStatus, String paymentStatus, String dispatchStatus, Integer etaMinutes,
			Boolean riderOnline) {
	}

	public record DelayView(boolean isDelayed, String primaryReason, List<String> secondaryReasons,
			Instant evaluatedAt) {
	}
}
