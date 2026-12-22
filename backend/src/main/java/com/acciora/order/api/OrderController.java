package com.acciora.order.api;

import com.acciora.order.api.dto.CreateOrderRequest;
import com.acciora.order.api.dto.OrderResponse;
import com.acciora.order.application.OrderCreationResult;
import com.acciora.order.application.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

	private final OrderService orderService;

	public OrderController(OrderService orderService) {
		this.orderService = orderService;
	}

	@PostMapping
	@PreAuthorize("hasRole('CUSTOMER')")
	public ResponseEntity<OrderResponse> create(
			@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
			@Valid @RequestBody CreateOrderRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		OrderCreationResult result = orderService.create(jwt, idempotencyKey, request);

		ResponseEntity.BodyBuilder builder = ResponseEntity.status(result.status())
				.header(HttpHeaders.LOCATION, "/api/orders/" + result.order().id());
		if (result.replayed()) {
			builder.header("Idempotency-Replayed", "true");
		}

		return builder.body(result.order());
	}

}
