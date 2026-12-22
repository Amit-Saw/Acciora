package com.acciora.dispatch.messaging;

/**
 * Processes an asynchronous dispatch message. Implementations must be durable
 * and idempotent: Redis Streams deliver at least once and the consumer
 * acknowledges a message only after this method returns without an exception.
 */
public interface DispatchMessageHandler {

	void handle(DispatchMessage message);
}
