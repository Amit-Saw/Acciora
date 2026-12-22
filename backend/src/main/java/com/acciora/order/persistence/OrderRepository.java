package com.acciora.order.persistence;

import com.acciora.order.domain.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

	long countByCustomerId(UUID customerId);

}
