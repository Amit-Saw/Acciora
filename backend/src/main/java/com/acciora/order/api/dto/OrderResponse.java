package com.acciora.order.api.dto;

import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderResponse(
		UUID id,
		UUID customerId,
		UUID restaurantId,
		OrderStatus status,
		PaymentStatus paymentStatus,
		BigDecimal total,
		String currency,
		Pickup pickup,
		Delivery delivery,
		Instant createdAt,
		Instant updatedAt) {

	public record Pickup(double lat, double lng) {
	}

	public record Delivery(double lat, double lng, String address) {
	}

	public static OrderResponse from(Order order) {
		return new OrderResponse(
				order.getId(),
				order.getCustomer().getId(),
				order.getRestaurant().getId(),
				order.getStatus(),
				order.getPaymentStatus(),
				order.getTotal(),
				order.getCurrency(),
				new Pickup(order.getPickupLatitude(), order.getPickupLongitude()),
				new Delivery(order.getDeliveryLatitude(), order.getDeliveryLongitude(), order.getDeliveryAddress()),
				order.getCreatedAt(),
				order.getUpdatedAt());
	}

}
