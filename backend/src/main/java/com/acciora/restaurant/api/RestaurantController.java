package com.acciora.restaurant.api;

import com.acciora.restaurant.api.dto.RestaurantPageResponse;
import com.acciora.restaurant.api.dto.RestaurantResponse;
import com.acciora.restaurant.application.RestaurantQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/restaurants")
@Validated
public class RestaurantController {

	private final RestaurantQueryService restaurantQueryService;

	public RestaurantController(RestaurantQueryService restaurantQueryService) {
		this.restaurantQueryService = restaurantQueryService;
	}

	@GetMapping
	public RestaurantPageResponse list(
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
			@RequestParam(required = false) String search,
			@RequestParam(name = "accepting_orders", defaultValue = "true") boolean acceptingOrders) {
		return restaurantQueryService.list(page, size, search, acceptingOrders);
	}

	@GetMapping("/{id}")
	public RestaurantResponse get(@PathVariable UUID id) {
		return restaurantQueryService.get(id);
	}

}
