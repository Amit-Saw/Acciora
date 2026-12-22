package com.acciora.order.application;

import com.acciora.auth.domain.Role;
import com.acciora.order.api.dto.OrderPageResponse;
import com.acciora.order.api.dto.OrderResponse;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.shared.error.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class OrderQueryService {

	private final OrderRepository orderRepository;

	public OrderQueryService(OrderRepository orderRepository) {
		this.orderRepository = orderRepository;
	}

	public OrderResponse get(UUID orderId, Jwt jwt) {
		Order order = orderRepository.findById(orderId).orElseThrow(this::notFound);
		if (!canAccess(order, jwt)) {
			throw notFound();
		}

		return OrderResponse.from(order);
	}

	public OrderPageResponse list(Jwt jwt, int page, int size, OrderStatus status, PaymentStatus paymentStatus,
			Instant from, Instant to) {
		Role role = Role.valueOf(jwt.getClaimAsString("role"));
		UUID actorId = actorId(jwt);
		Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

		if (role == Role.RIDER) {
			// Rider visibility requires an active assignment, introduced with dispatch.
			return new OrderPageResponse(List.of(), page, size, 0, 0);
		}

		Specification<Order> specification = (root, query, criteriaBuilder) -> {
			List<Predicate> predicates = new ArrayList<>();
			if (role == Role.CUSTOMER) {
				predicates.add(criteriaBuilder.equal(root.get("customer").get("id"), actorId));
			}
			if (role == Role.RESTAURANT) {
				predicates.add(criteriaBuilder.equal(root.get("restaurant").get("id"), actorId));
			}
			if (status != null) {
				predicates.add(criteriaBuilder.equal(root.get("status"), status));
			}
			if (paymentStatus != null) {
				predicates.add(criteriaBuilder.equal(root.get("paymentStatus"), paymentStatus));
			}
			if (from != null) {
				predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), from));
			}
			if (to != null) {
				predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("createdAt"), to));
			}
			return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
		};

		Page<Order> result = orderRepository.findAll(specification, pageable);

		return new OrderPageResponse(result.getContent().stream().map(OrderResponse::from).toList(),
				result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
	}

	private boolean canAccess(Order order, Jwt jwt) {
		Role role = Role.valueOf(jwt.getClaimAsString("role"));
		UUID actorId = actorId(jwt);

		return switch (role) {
			case CUSTOMER -> order.getCustomer().getId().equals(actorId);
			case RESTAURANT -> order.getRestaurant().getId().equals(actorId);
			case RIDER -> false; // requires an active assignment, introduced with dispatch
			case ADMIN -> true;
		};
	}

	private UUID actorId(Jwt jwt) {
		return UUID.fromString(jwt.getClaimAsString("actor_id"));
	}

	private ResourceNotFoundException notFound() {
		return new ResourceNotFoundException("ORDER_NOT_FOUND", "The requested order does not exist.");
	}

}
