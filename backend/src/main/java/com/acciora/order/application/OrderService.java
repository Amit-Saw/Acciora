package com.acciora.order.application;

import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.order.api.dto.CreateOrderRequest;
import com.acciora.order.api.dto.OrderResponse;
import com.acciora.order.domain.IdempotencyRecord;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.OrderStatusHistory;
import com.acciora.order.persistence.IdempotencyRecordRepository;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.order.persistence.OrderStatusHistoryRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.shared.error.BusinessConflictException;
import com.acciora.shared.error.InvalidRequestException;
import com.acciora.shared.error.ResourceNotFoundException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class OrderService {

	private static final String CREATE_OPERATION = "CREATE_ORDER";

	private static final int MAX_IDEMPOTENCY_KEY_LENGTH = 255;

	private final CustomerRepository customerRepository;
	private final RestaurantRepository restaurantRepository;
	private final OrderRepository orderRepository;
	private final OrderStatusHistoryRepository historyRepository;
	private final IdempotencyRecordRepository idempotencyRecordRepository;
	private final ObjectMapper objectMapper;

	public OrderService(CustomerRepository customerRepository, RestaurantRepository restaurantRepository,
			OrderRepository orderRepository, OrderStatusHistoryRepository historyRepository,
			IdempotencyRecordRepository idempotencyRecordRepository, ObjectMapper objectMapper) {
		this.customerRepository = customerRepository;
		this.restaurantRepository = restaurantRepository;
		this.orderRepository = orderRepository;
		this.historyRepository = historyRepository;
		this.idempotencyRecordRepository = idempotencyRecordRepository;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public OrderCreationResult create(Jwt jwt, String idempotencyKey, CreateOrderRequest request) {
		String key = validateIdempotencyKey(idempotencyKey);
		UUID userId = UUID.fromString(jwt.getSubject());
		Customer customer = customerRepository.findByUserId(userId)
				.orElseThrow(() -> new BusinessConflictException("ACCESS_DENIED",
						"Only customer actors can create orders."));
		Restaurant restaurant = restaurantRepository.findById(request.restaurantId())
				.orElseThrow(() -> new ResourceNotFoundException("RESTAURANT_NOT_FOUND",
						"The requested restaurant does not exist."));
		if (!restaurant.isEnabled() || !restaurant.isAcceptingOrders()) {
			throw new BusinessConflictException("RESTAURANT_UNAVAILABLE",
					"The restaurant is not accepting orders.");
		}

		String requestHash = fingerprint(request);
		UUID recordId = UUID.randomUUID();
		int claimed = idempotencyRecordRepository.tryInsert(recordId, customer.getId(), CREATE_OPERATION, key,
				requestHash, Instant.now());

		if (claimed == 0) {
			return replay(customer.getId(), key, requestHash);
		}

		Order order = orderRepository.saveAndFlush(new Order(customer, restaurant, request.total(), "INR",
				request.deliveryLat(), request.deliveryLng(), request.deliveryAddress()));
		historyRepository.save(new OrderStatusHistory(order, null, OrderStatus.PLACED, userId, "Order created"));

		OrderResponse response = OrderResponse.from(order);
		IdempotencyRecord record = idempotencyRecordRepository.findById(recordId)
				.orElseThrow(() -> new IllegalStateException("Claimed idempotency record is missing."));
		record.complete(order, 201, objectMapper.writeValueAsString(response));

		return new OrderCreationResult(response, 201, false);
	}

	private OrderCreationResult replay(UUID customerId, String key, String requestHash) {
		IdempotencyRecord existing = idempotencyRecordRepository
				.findByScopeForUpdate(customerId, CREATE_OPERATION, key)
				.orElseThrow(() -> new IllegalStateException("Idempotency record is missing after conflict."));

		if (!existing.getRequestHash().equals(requestHash)) {
			throw new BusinessConflictException("IDEMPOTENCY_KEY_CONFLICT",
					"This idempotency key was already used with a different request.");
		}
		if (existing.getResponseBody() == null || existing.getResponseStatus() == null) {
			throw new BusinessConflictException("IDEMPOTENCY_KEY_IN_PROGRESS",
					"An equivalent request is still being processed.");
		}

		OrderResponse response = objectMapper.readValue(existing.getResponseBody(), OrderResponse.class);
		return new OrderCreationResult(response, existing.getResponseStatus(), true);
	}

	private String validateIdempotencyKey(String idempotencyKey) {
		if (idempotencyKey == null || idempotencyKey.isBlank()) {
			throw new InvalidRequestException("The Idempotency-Key header is required.",
					java.util.List.of(new com.acciora.shared.error.ErrorResponse.Detail("Idempotency-Key",
							"Header must not be missing or blank.")));
		}
		String trimmed = idempotencyKey.trim();
		if (trimmed.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
			throw new InvalidRequestException("The Idempotency-Key header is too long.",
					java.util.List.of(new com.acciora.shared.error.ErrorResponse.Detail("Idempotency-Key",
							"Header must be at most 255 characters.")));
		}
		return trimmed;
	}

	private String fingerprint(CreateOrderRequest request) {
		String canonical = String.join("\n",
				request.restaurantId().toString(),
				request.total().stripTrailingZeros().toPlainString(),
				BigDecimal.valueOf(request.deliveryLat()).stripTrailingZeros().toPlainString(),
				BigDecimal.valueOf(request.deliveryLng()).stripTrailingZeros().toPlainString(),
				request.deliveryAddress() == null ? "" : request.deliveryAddress().trim());

		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(canonical.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available.", exception);
		}
	}

}
