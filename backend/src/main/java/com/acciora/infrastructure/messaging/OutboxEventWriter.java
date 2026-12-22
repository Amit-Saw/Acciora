package com.acciora.infrastructure.messaging;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Component
public class OutboxEventWriter {

	private final JdbcTemplate jdbc;
	private final ObjectMapper mapper;

	public OutboxEventWriter(JdbcTemplate jdbc, ObjectMapper mapper) {
		this.jdbc = jdbc;
		this.mapper = mapper;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void orderStatusChanged(UUID orderId, long version, String status, Instant occurredAt) {
		UUID eventId = UUID.randomUUID();
		String eventType = "ORDER_" + status;
		String payload = mapper.writeValueAsString(Map.of(
				"event_id", eventId, "event_type", eventType, "aggregate_type", "ORDER",
				"aggregate_id", orderId, "aggregate_version", version,
				"occurred_at", occurredAt, "schema_version", 1,
				"payload", Map.of("order_id", orderId, "status", status)));
		jdbc.update("""
				INSERT INTO outbox_events
				(id, aggregate_type, aggregate_id, event_type, payload, status, available_at, created_at)
				VALUES (?, 'ORDER', ?, ?, CAST(? AS jsonb), 'PENDING', ?, ?)
				""", eventId, orderId, eventType, payload, Timestamp.from(occurredAt), Timestamp.from(occurredAt));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void paymentConfirmed(UUID orderId, Instant occurredAt) {
		UUID eventId = UUID.randomUUID();
		String payload = mapper.writeValueAsString(Map.of(
				"event_id", eventId, "event_type", "PAYMENT_CONFIRMED", "aggregate_type", "ORDER",
				"aggregate_id", orderId, "occurred_at", occurredAt, "schema_version", 1,
				"payload", Map.of("order_id", orderId)));
		jdbc.update("""
				INSERT INTO outbox_events
				(id, aggregate_type, aggregate_id, event_type, payload, status, available_at, created_at)
				VALUES (?, 'ORDER', ?, 'PAYMENT_CONFIRMED', CAST(? AS jsonb), 'PENDING', ?, ?)
				""", eventId, orderId, payload, Timestamp.from(occurredAt), Timestamp.from(occurredAt));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void dispatchRequested(UUID orderId, UUID dispatchJobId, Instant occurredAt) {
		UUID eventId = UUID.randomUUID();
		String payload = mapper.writeValueAsString(Map.of(
				"event_id", eventId, "event_type", "DISPATCH_REQUESTED", "aggregate_type", "ORDER",
				"aggregate_id", orderId, "occurred_at", occurredAt, "schema_version", 1,
				"payload", Map.of("order_id", orderId, "dispatch_job_id", dispatchJobId)));
		jdbc.update("""
				INSERT INTO outbox_events
				(id, aggregate_type, aggregate_id, event_type, payload, status, available_at, created_at)
				VALUES (?, 'ORDER', ?, 'DISPATCH_REQUESTED', CAST(? AS jsonb), 'PENDING', ?, ?)
				""", eventId, orderId, payload, Timestamp.from(occurredAt), Timestamp.from(occurredAt));
	}
}
