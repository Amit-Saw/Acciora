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
		append(orderId, "ORDER_" + status, occurredAt,
				Map.of("order_id", orderId, "status", status, "order_version", version));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void paymentConfirmed(UUID orderId, Instant occurredAt) {
		append(orderId, "PAYMENT_CONFIRMED", occurredAt, Map.of("order_id", orderId));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void dispatchRequested(UUID orderId, UUID dispatchJobId, Instant occurredAt) {
		append(orderId, "DISPATCH_REQUESTED", occurredAt,
				Map.of("order_id", orderId, "dispatch_job_id", dispatchJobId));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void riderAssigned(UUID orderId, UUID assignmentId, UUID riderId, Instant occurredAt) {
		append(orderId, "RIDER_ASSIGNED", occurredAt,
				Map.of("order_id", orderId, "assignment_id", assignmentId, "rider_id", riderId));
	}

	/**
	 * Appends a durable event inside the caller's transaction. Publication is at
	 * least once, so consumers must remain idempotent.
	 */
	private void append(UUID orderId, String eventType, Instant occurredAt, Map<String, Object> payload) {
		UUID eventId = UUID.randomUUID();
		String body = mapper.writeValueAsString(Map.of(
				"event_id", eventId, "event_type", eventType, "aggregate_type", "ORDER",
				"aggregate_id", orderId, "occurred_at", occurredAt, "schema_version", 1,
				"payload", payload));
		jdbc.update("""
				INSERT INTO outbox_events
				(id, aggregate_type, aggregate_id, event_type, payload, status, available_at, created_at)
				VALUES (?, 'ORDER', ?, ?, CAST(? AS jsonb), 'PENDING', ?, ?)
				""", eventId, orderId, eventType, body, Timestamp.from(occurredAt), Timestamp.from(occurredAt));
	}

}
