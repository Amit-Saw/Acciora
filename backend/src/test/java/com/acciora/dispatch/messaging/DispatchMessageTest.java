package com.acciora.dispatch.messaging;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DispatchMessageTest {

	@Test
	void shouldParseCompleteMessage() {
		UUID eventId = UUID.randomUUID();
		UUID aggregateId = UUID.randomUUID();

		DispatchMessage message = DispatchMessage.from(Map.of("event_id", eventId.toString(),
				"event_type", "DISPATCH_REQUESTED", "aggregate_id", aggregateId.toString(), "payload", "{}"));

		assertEquals(eventId, message.eventId());
		assertEquals(aggregateId, message.aggregateId());
		assertEquals("DISPATCH_REQUESTED", message.eventType());
		assertEquals("{}", message.payload());
	}

	@Test
	void shouldRejectMissingFields() {
		assertThrows(IllegalArgumentException.class, () -> DispatchMessage.from(Map.of()));
		assertThrows(IllegalArgumentException.class,
				() -> DispatchMessage.from(Map.of("event_id", UUID.randomUUID().toString())));
	}

	@Test
	void shouldRejectInvalidIdentifiers() {
		assertThrows(IllegalArgumentException.class, () -> DispatchMessage.from(Map.of("event_id", "not-a-uuid",
				"event_type", "DISPATCH_REQUESTED", "aggregate_id", UUID.randomUUID().toString())));
		assertThrows(IllegalArgumentException.class, () -> DispatchMessage.from(Map.of("event_id",
				UUID.randomUUID().toString(), "event_type", "DISPATCH_REQUESTED", "aggregate_id", "not-a-uuid")));
	}
}
