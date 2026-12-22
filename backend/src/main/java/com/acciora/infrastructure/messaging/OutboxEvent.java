package com.acciora.infrastructure.messaging;

import java.util.UUID;

public record OutboxEvent(UUID id, String eventType, UUID aggregateId, String payload, int attempts) {
}
