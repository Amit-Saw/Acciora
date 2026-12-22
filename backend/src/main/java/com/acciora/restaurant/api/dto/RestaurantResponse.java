package com.acciora.restaurant.api.dto;

import com.acciora.restaurant.domain.Restaurant;

import java.util.UUID;

public record RestaurantResponse(
		UUID id,
		String name,
		double lat,
		double lng,
		String address,
		boolean acceptingOrders) {

	public static RestaurantResponse from(Restaurant restaurant) {
		return new RestaurantResponse(restaurant.getId(), restaurant.getName(), restaurant.getLatitude(),
				restaurant.getLongitude(), restaurant.getAddress(), restaurant.isAcceptingOrders());
	}

}
