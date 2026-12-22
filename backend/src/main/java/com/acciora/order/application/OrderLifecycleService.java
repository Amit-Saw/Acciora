package com.acciora.order.application;

import com.acciora.auth.domain.Role;
import com.acciora.infrastructure.messaging.OutboxEventWriter;
import com.acciora.order.api.dto.OrderResponse;
import com.acciora.order.api.dto.UpdateOrderStatusRequest;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.OrderStatusHistory;
import com.acciora.order.domain.OrderTransitionPolicy;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.order.persistence.OrderStatusHistoryRepository;
import com.acciora.shared.error.ForbiddenOperationException;
import com.acciora.shared.error.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class OrderLifecycleService {

	private final OrderRepository orders;
	private final OrderStatusHistoryRepository history;
	private final OutboxEventWriter outbox;
	private final JdbcTemplate jdbc;
	private final Clock clock;
	private final RiderAssignmentPort riderAssignmentPort;

	public OrderLifecycleService(OrderRepository orders, OrderStatusHistoryRepository history,
			OutboxEventWriter outbox, JdbcTemplate jdbc, Clock clock, RiderAssignmentPort riderAssignmentPort) {
		this.orders = orders;
		this.history = history;
		this.outbox = outbox;
		this.jdbc = jdbc;
		this.clock = clock;
		this.riderAssignmentPort = riderAssignmentPort;
	}

	@Transactional
	public OrderResponse update(UUID orderId, Jwt jwt, UpdateOrderStatusRequest request) {
		// PostgreSQL timeouts bound actual lock waits, independently of JPA hint support.
		jdbc.execute("SET LOCAL lock_timeout = '5s'");
		jdbc.execute("SET LOCAL statement_timeout = '10s'");
		Order order = orders.findByIdForUpdate(orderId).orElseThrow(this::notFound);
		UUID userId = UUID.fromString(jwt.getSubject());
		Role role = Role.valueOf(jwt.getClaimAsString("role"));
		authorizeOwnership(order, userId, role);
		if (!OrderTransitionPolicy.permitsTarget(request.status(), role)) {
			throw new ForbiddenOperationException("You cannot perform this order status operation.");
		}
		if (order.getStatus() == request.status()) {
			// Replays retain the original actor restrictions, including cancellation's source state.
			boolean authorizedReplay = history.findAllByOrderIdOrderByOccurredAtAsc(orderId).stream()
					.anyMatch(entry -> entry.getNewStatus() == request.status()
							&& entry.getPreviousStatus() != null
							&& OrderTransitionPolicy.permits(entry.getPreviousStatus(), request.status(), role));
			if (!authorizedReplay) {
				throw new ForbiddenOperationException("You cannot replay this order status operation.");
			}
			return OrderResponse.from(order);
		}
		OrderStatus previous = order.getStatus();
		Instant now = clock.instant();
		order.transitionTo(request.status(), role, now, request.reason());
		orders.flush();
		if (order.getStatus() == OrderStatus.DELIVERED) {
			riderAssignmentPort.terminateOnCompletion(orderId);
		}
		else if (order.getStatus() == OrderStatus.CANCELLED) {
			riderAssignmentPort.terminateOnCancellation(orderId);
		}
		history.save(new OrderStatusHistory(order, previous, order.getStatus(), userId, request.reason(), now));
		outbox.orderStatusChanged(orderId, order.getVersion(), order.getStatus().name(), now);
		return OrderResponse.from(order);
	}

	private void authorizeOwnership(Order order, UUID userId, Role role) {
		boolean associated = switch (role) {
			case CUSTOMER -> order.getCustomer().getUser().getId().equals(userId);
			case RESTAURANT -> order.getRestaurant().getUser().getId().equals(userId);
			case ADMIN -> true;
			case RIDER -> riderAssignmentPort.isAssignedRider(order.getId(), userId);
		};
		if (!associated) {
			throw notFound();
		}
	}

	private ResourceNotFoundException notFound() {
		return new ResourceNotFoundException("ORDER_NOT_FOUND", "The requested order does not exist.");
	}
}
