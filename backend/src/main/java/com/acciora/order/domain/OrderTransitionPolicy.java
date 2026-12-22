package com.acciora.order.domain;

import com.acciora.auth.domain.Role;

import java.util.Map;
import java.util.Set;

public final class OrderTransitionPolicy {

	private record Transition(OrderStatus current, OrderStatus target) {
	}

	private static final Map<Transition, Set<Role>> PERMITTED = Map.of(
			new Transition(OrderStatus.PLACED, OrderStatus.ACCEPTED), Set.of(Role.RESTAURANT),
			new Transition(OrderStatus.PLACED, OrderStatus.CANCELLED), Set.of(Role.CUSTOMER, Role.RESTAURANT),
			new Transition(OrderStatus.ACCEPTED, OrderStatus.READY), Set.of(Role.RESTAURANT),
			new Transition(OrderStatus.ACCEPTED, OrderStatus.CANCELLED), Set.of(Role.RESTAURANT),
			new Transition(OrderStatus.READY, OrderStatus.PICKED_UP), Set.of(Role.RIDER),
			new Transition(OrderStatus.PICKED_UP, OrderStatus.DELIVERED), Set.of(Role.RIDER));

	private OrderTransitionPolicy() {
	}

	/**
	 * Checks state and role only. The transactional application service must also
	 * establish ownership, verified payment and active assignment prerequisites.
	 * Same-state retries are authorized separately and must not create transitions.
	 */
	public static boolean permits(OrderStatus current, OrderStatus target, Role role) {
		return PERMITTED.getOrDefault(new Transition(current, target), Set.of()).contains(role);
	}

	public static boolean permitsTarget(OrderStatus target, Role role) {
		return PERMITTED.entrySet().stream()
				.anyMatch(entry -> entry.getKey().target() == target && entry.getValue().contains(role));
	}

}
