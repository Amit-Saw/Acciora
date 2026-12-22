package com.acciora.restaurant.application;

import com.acciora.restaurant.api.dto.RestaurantPageResponse;
import com.acciora.restaurant.api.dto.RestaurantResponse;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.shared.error.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class RestaurantQueryService {

	private final RestaurantRepository restaurantRepository;

	public RestaurantQueryService(RestaurantRepository restaurantRepository) {
		this.restaurantRepository = restaurantRepository;
	}

	public RestaurantPageResponse list(int page, int size, String search, boolean acceptingOrders) {
		String normalizedSearch = (search == null || search.isBlank()) ? null : search.trim();
		Page<RestaurantResponse> result = restaurantRepository
				.findDiscoverable(acceptingOrders, normalizedSearch, PageRequest.of(page, size))
				.map(RestaurantResponse::from);

		return new RestaurantPageResponse(result.getContent(), result.getNumber(), result.getSize(),
				result.getTotalElements(), result.getTotalPages());
	}

	public RestaurantResponse get(UUID id) {
		return restaurantRepository.findById(id)
				.filter(restaurant -> restaurant.isEnabled())
				.map(RestaurantResponse::from)
				.orElseThrow(() -> new ResourceNotFoundException("RESTAURANT_NOT_FOUND",
						"The requested restaurant does not exist."));
	}

}
