package com.acciora.order.application;

import com.acciora.auth.domain.Role;
import com.acciora.order.domain.Order;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Single authoritative resource-access rule for reading or tracking an order. */
@Component
public class OrderAccessPolicy {

	private final RiderAssignmentPort riderAssignmentPort;

	public OrderAccessPolicy(RiderAssignmentPort riderAssignmentPort) {
		this.riderAssignmentPort = riderAssignmentPort;
	}

	public boolean canAccess(Order order, Jwt jwt) {
		return canAccess(order, UUID.fromString(jwt.getSubject()), Role.valueOf(jwt.getClaimAsString("role")));
	}

	public boolean canAccess(Order order, UUID userId, Role role) {
		return switch (role) {
			case CUSTOMER -> order.getCustomer().getUser().getId().equals(userId);
			case RESTAURANT -> order.getRestaurant().getUser().getId().equals(userId);
			case RIDER -> riderAssignmentPort.isAssignedRider(order.getId(), userId);
			case ADMIN -> true;
		};
	}
}
