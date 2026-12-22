package com.acciora.order.domain;

import com.acciora.auth.domain.Role;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrderTransitionPolicyTest {

	record Transition(OrderStatus current, OrderStatus target, Role role) {
	}

	static Stream<Transition> transitions() {
		return Stream.of(OrderStatus.values()).flatMap(current ->
				Stream.of(OrderStatus.values()).flatMap(target ->
						Stream.of(Role.values()).map(role -> new Transition(current, target, role))));
	}

	@ParameterizedTest
	@MethodSource("transitions")
	void shouldEnforceApprovedTransitionMatrix(Transition transition) {
		boolean expected = switch (transition.role()) {
			case CUSTOMER -> transition.current() == OrderStatus.PLACED
					&& transition.target() == OrderStatus.CANCELLED;
			case RESTAURANT -> (transition.current() == OrderStatus.PLACED
					&& (transition.target() == OrderStatus.ACCEPTED || transition.target() == OrderStatus.CANCELLED))
					|| (transition.current() == OrderStatus.ACCEPTED
					&& (transition.target() == OrderStatus.READY || transition.target() == OrderStatus.CANCELLED));
			case RIDER -> (transition.current() == OrderStatus.READY && transition.target() == OrderStatus.PICKED_UP)
					|| (transition.current() == OrderStatus.PICKED_UP && transition.target() == OrderStatus.DELIVERED);
			case ADMIN -> false;
		};
		assertEquals(expected, OrderTransitionPolicy.permits(
				transition.current(), transition.target(), transition.role()), transition.toString());
	}

}
