package com.acciora.order.persistence;

import com.acciora.order.domain.OrderStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OrderStatusHistoryRepository extends JpaRepository<OrderStatusHistory, UUID> {

	List<OrderStatusHistory> findAllByOrderIdOrderByOccurredAtAsc(UUID orderId);

}
