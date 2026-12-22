package com.acciora.order.application;

import com.acciora.order.api.dto.OrderResponse;

public record OrderCreationResult(OrderResponse order, int status, boolean replayed) {
}
