package com.acciora.restaurant.api.dto;

import java.util.List;

public record RestaurantPageResponse(
		List<RestaurantResponse> restaurants,
		int page,
		int size,
		long totalElements,
		int totalPages) {
}
