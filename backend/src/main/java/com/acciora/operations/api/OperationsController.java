package com.acciora.operations.api;

import com.acciora.infrastructure.observability.RuntimeDiagnosticsService;
import com.acciora.operations.api.dto.DelayedOrderPageResponse;
import com.acciora.operations.api.dto.OverviewResponse;
import com.acciora.operations.application.OperationsService;
import com.acciora.order.api.dto.OrderPageResponse;
import com.acciora.order.application.OrderQueryService;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.PaymentStatus;
import com.acciora.shared.error.ErrorResponse;
import com.acciora.shared.error.InvalidRequestException;
import com.acciora.support.delay.DelayReason;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@Validated
public class OperationsController {

	private final OperationsService operations;
	private final OrderQueryService orders;
	private final RuntimeDiagnosticsService diagnostics;

	public OperationsController(OperationsService operations, OrderQueryService orders,
			RuntimeDiagnosticsService diagnostics) {
		this.operations = operations;
		this.orders = orders;
		this.diagnostics = diagnostics;
	}

	@GetMapping("/diagnostics")
	public Map<String, Object> diagnostics() {
		return diagnostics.snapshot();
	}

	@GetMapping("/overview")
	public OverviewResponse overview() {
		return operations.overview();
	}

	@GetMapping("/orders")
	public OrderPageResponse orders(
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
			@RequestParam(required = false) OrderStatus status,
			@RequestParam(name = "payment_status", required = false) PaymentStatus paymentStatus,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
			@AuthenticationPrincipal Jwt jwt) {
		validateRange(from, to);
		return orders.list(jwt, page, size, status, paymentStatus, from, to);
	}

	@GetMapping("/delays")
	public DelayedOrderPageResponse delays(
			@RequestParam(required = false) DelayReason reason,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
		validateRange(from, to);
		return operations.delays(reason, page, size, from, to);
	}

	private void validateRange(Instant from, Instant to) {
		if (from != null && to != null && from.isAfter(to)) {
			throw new InvalidRequestException("Invalid date range.",
					List.of(new ErrorResponse.Detail("to", "Must not precede from.")));
		}
	}
}
