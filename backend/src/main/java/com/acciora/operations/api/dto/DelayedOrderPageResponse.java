package com.acciora.operations.api.dto;

import com.acciora.support.delay.DelayReason;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DelayedOrderPageResponse(List<DelayedOrder> orders, int page, int size, long totalElements,
		int totalPages) {

	public record DelayedOrder(UUID orderId, String status, DelayReason primaryReason, Long delayMinutes,
			UUID riderId, Instant evaluatedAt, List<DelayReason> supportingReasons) {
	}
}
