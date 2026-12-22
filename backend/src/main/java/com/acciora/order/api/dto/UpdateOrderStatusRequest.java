package com.acciora.order.api.dto;

import com.acciora.order.domain.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateOrderStatusRequest(@NotNull OrderStatus status, @Size(max = 500) String reason) {
}
