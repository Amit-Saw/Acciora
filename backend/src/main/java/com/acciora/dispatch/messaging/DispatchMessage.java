package com.acciora.dispatch.messaging;

import java.util.Map;
import java.util.UUID;

public record DispatchMessage(UUID eventId, String eventType, UUID aggregateId, String payload) {

	public static DispatchMessage from(Map<Object, Object> fields) {
		Object eventId = fields.get("event_id");
		Object eventType = fields.get("event_type");
		Object aggregateId = fields.get("aggregate_id");
		if (eventId == null || eventType == null || aggregateId == null) {
			throw new IllegalArgumentException("Dispatch message is missing required fields");
		}
		return new DispatchMessage(UUID.fromString(eventId.toString()), eventType.toString(),
				UUID.fromString(aggregateId.toString()), String.valueOf(fields.getOrDefault("payload", "")));
	}
}
