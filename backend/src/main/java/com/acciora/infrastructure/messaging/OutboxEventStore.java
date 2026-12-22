package com.acciora.infrastructure.messaging;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public class OutboxEventStore {

	private final JdbcTemplate jdbc;

	public OutboxEventStore(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public List<OutboxEvent> claimBatch(UUID leaseToken, Instant now, Instant leaseUntil, int batchSize) {
		return jdbc.query("""
				UPDATE outbox_events
				SET status = 'PROCESSING', lease_token = ?, lease_until = ?, attempts = attempts + 1
				WHERE id IN (
				    SELECT id FROM outbox_events
				    WHERE (status = 'PENDING' AND available_at <= ?)
				       OR (status = 'PROCESSING' AND lease_until < ?)
				    ORDER BY created_at
				    LIMIT ?
				    FOR UPDATE SKIP LOCKED)
				RETURNING id, event_type, aggregate_id, payload::text AS payload, attempts
				""",
				(resultSet, index) -> new OutboxEvent(resultSet.getObject("id", UUID.class),
						resultSet.getString("event_type"), resultSet.getObject("aggregate_id", UUID.class),
						resultSet.getString("payload"), resultSet.getInt("attempts")),
				leaseToken, Timestamp.from(leaseUntil), Timestamp.from(now), Timestamp.from(now), batchSize);
	}

	public boolean markPublished(UUID id, UUID leaseToken, Instant publishedAt) {
		return jdbc.update("""
				UPDATE outbox_events
				SET status = 'PUBLISHED', published_at = ?, lease_until = NULL, lease_token = NULL
				WHERE id = ? AND lease_token = ?
				""", Timestamp.from(publishedAt), id, leaseToken) == 1;
	}

	public boolean markFailed(UUID id, UUID leaseToken, Instant retryAt, String error) {
		return jdbc.update("""
				UPDATE outbox_events
				SET status = CASE WHEN attempts >= 10 THEN 'FAILED' ELSE 'PENDING' END,
				    available_at = ?, last_error = ?, lease_until = NULL, lease_token = NULL
				WHERE id = ? AND lease_token = ?
				""", Timestamp.from(retryAt), error, id, leaseToken) == 1;
	}
}
