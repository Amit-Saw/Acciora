package com.acciora.order.application;

import java.util.UUID;

/**
 * Narrow order-side view of rider assignments, implemented by the dispatch
 * module so the order lifecycle never depends on dispatch internals.
 */
public interface RiderAssignmentPort {

	boolean isAssignedRider(UUID orderId, UUID userId);

	void terminateOnCompletion(UUID orderId);

	void terminateOnCancellation(UUID orderId);
}
