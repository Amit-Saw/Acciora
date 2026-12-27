package com.acciora.order.api;

import com.acciora.order.api.dto.CreateOrderRequest;
import com.acciora.order.api.dto.OrderPageResponse;
import com.acciora.order.api.dto.OrderResponse;
import com.acciora.order.api.dto.UpdateOrderStatusRequest;
import com.acciora.order.application.OrderLifecycleService;
import com.acciora.order.application.OrderCreationResult;
import com.acciora.order.application.OrderQueryService;
import com.acciora.order.application.OrderService;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@Validated
public class OrderController {

	private final OrderService orderService;

	private final OrderQueryService orderQueryService;
	private final OrderLifecycleService orderLifecycleService;

	public OrderController(OrderService orderService, OrderQueryService orderQueryService,
			OrderLifecycleService orderLifecycleService) {
		this.orderService = orderService;
		this.orderQueryService = orderQueryService;
		this.orderLifecycleService = orderLifecycleService;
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

	@GetMapping("/{id}")
	public OrderResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
		return orderQueryService.get(id, jwt);
	}

	@PostMapping("/{id}/status")
	public OrderResponse updateStatus(@PathVariable UUID id, @Valid @RequestBody UpdateOrderStatusRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return orderLifecycleService.update(id, jwt, request);
	}

	@GetMapping
	public OrderPageResponse list(
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
			@RequestParam(required = false) OrderStatus status,
			@RequestParam(name = "payment_status", required = false) PaymentStatus paymentStatus,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
			@RequestParam(required = false) @Pattern(regexp = "created_at,(asc|desc)") String sort,
			@AuthenticationPrincipal Jwt jwt) {
		return orderQueryService.list(jwt, page, size, status, paymentStatus, from, to, sort);
	}

}
