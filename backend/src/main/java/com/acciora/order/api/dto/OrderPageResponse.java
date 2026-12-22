package com.acciora.order.api.dto;

import java.util.List;

public record OrderPageResponse(
		List<OrderResponse> orders,
		int page,
		int size,
		long totalElements,
		int totalPages) {
}
