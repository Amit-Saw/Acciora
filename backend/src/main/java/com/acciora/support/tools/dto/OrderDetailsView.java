package com.acciora.support.tools.dto;

import com.acciora.order.domain.Order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderDetailsView(UUID orderId, String status, String paymentStatus, BigDecimal total,
		String currency, Instant createdAt, Instant acceptedAt, Instant readyAt, Instant pickedUpAt,
		Instant deliveredAt, Instant cancelledAt) {

	public static OrderDetailsView from(Order order) {
		return new OrderDetailsView(order.getId(), order.getStatus().name(), order.getPaymentStatus().name(),
				order.getTotal(), order.getCurrency(), order.getCreatedAt(), order.getAcceptedAt(),
				order.getReadyAt(), order.getPickedUpAt(), order.getDeliveredAt(), order.getCancelledAt());
	}
}
