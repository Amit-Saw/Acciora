package com.acciora.restaurant.persistence;

import com.acciora.restaurant.domain.Restaurant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RestaurantRepository extends JpaRepository<Restaurant, UUID> {

	Optional<Restaurant> findByUserId(UUID userId);

	@Query("""
			select r from Restaurant r
			where r.enabled = true
			  and r.acceptingOrders = :acceptingOrders
			  and lower(r.name) like lower(concat('%', coalesce(:search, ''), '%'))
			""")
	Page<Restaurant> findDiscoverable(@Param("acceptingOrders") boolean acceptingOrders,
			@Param("search") String search, Pageable pageable);

}
