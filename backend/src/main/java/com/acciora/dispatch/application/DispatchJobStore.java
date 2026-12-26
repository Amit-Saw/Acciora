package com.acciora.dispatch.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class DispatchJobStore {

	private final JdbcTemplate jdbc;

	public DispatchJobStore(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Claims a job atomically. Only one worker can hold the lease; expired leases
	 * from crashed workers become claimable and attempts are counted per claim.
	 */
	public Optional<DispatchJobClaim> claim(UUID orderId, UUID leaseToken, Instant now, Instant leaseUntil) {
		return jdbc.query("""
				UPDATE dispatch_jobs
				SET status = 'PROCESSING', lease_token = ?, lease_until = ?,
				    attempt_count = attempt_count + 1, last_attempt_at = ?, updated_at = ?
				WHERE order_id = ?
				  AND (status = 'PENDING'
				       OR (status = 'WAITING_FOR_RIDER'
				           AND (next_attempt_at IS NULL OR next_attempt_at <= ?))
				       OR (status = 'PROCESSING' AND lease_until < ?))
				RETURNING id, order_id, attempt_count, lease_token
				""",
				(resultSet, index) -> new DispatchJobClaim(resultSet.getObject("id", UUID.class),
						resultSet.getObject("order_id", UUID.class), resultSet.getInt("attempt_count"),
						resultSet.getObject("lease_token", UUID.class)),
				leaseToken, Timestamp.from(leaseUntil), Timestamp.from(now), Timestamp.from(now), orderId,
				Timestamp.from(now), Timestamp.from(now)).stream().findFirst();
	}

	/**
	 * Releases an owned claim for a later retry. The lease token comparison makes
	 * a stale worker's write impossible after its lease has been reclaimed.
	 */
	public boolean releaseForRetry(UUID jobId, UUID leaseToken, Instant nextAttemptAt, String reason, Instant now) {
		return jdbc.update("""
				UPDATE dispatch_jobs
				SET status = 'WAITING_FOR_RIDER', lease_token = NULL, lease_until = NULL,
				    next_attempt_at = ?, last_failure_reason = ?, updated_at = ?
				WHERE id = ? AND lease_token = ?
				""", Timestamp.from(nextAttemptAt), reason, Timestamp.from(now), jobId, leaseToken) == 1;
	}

	public int recoverExpiredLeases(Instant now) {
		return jdbc.update("""
				UPDATE dispatch_jobs
				SET status = 'PENDING', lease_token = NULL, lease_until = NULL,
				    next_attempt_at = ?, updated_at = ?
				WHERE status = 'PROCESSING' AND lease_until < ?
				""", Timestamp.from(now), Timestamp.from(now), Timestamp.from(now));
	}

	public List<UUID> findDueOrderIds(Instant now, int limit) {
		return jdbc.query("""
				SELECT order_id FROM dispatch_jobs
				WHERE status IN ('PENDING', 'WAITING_FOR_RIDER')
				  AND (next_attempt_at IS NULL OR next_attempt_at <= ?)
				-- Never-attempted work first: a large retry backlog must not starve new orders.
				ORDER BY last_attempt_at ASC NULLS FIRST, updated_at
				LIMIT ?
				""", (resultSet, index) -> resultSet.getObject("order_id", UUID.class), Timestamp.from(now), limit);
	}

	public void ensureJob(UUID orderId, Instant now) {
		jdbc.update("""
				INSERT INTO dispatch_jobs (id, order_id, status, attempt_count, created_at, updated_at)
				VALUES (?, ?, 'PENDING', 0, ?, ?)
				ON CONFLICT (order_id) DO NOTHING
				""", UUID.randomUUID(), orderId, Timestamp.from(now), Timestamp.from(now));
	}

	/**
	 * Repairs dispatch intents whose stream notification was lost after order
	 * acceptance. The unique order constraint makes this safe across schedulers.
	 */
	public int reconcileMissingJobs(Instant now, int limit) {
		return jdbc.update("""
				INSERT INTO dispatch_jobs (id, order_id, status, attempt_count, created_at, updated_at)
				SELECT gen_random_uuid(), eligible.id, 'PENDING', 0, ?, ?
				FROM (
				    SELECT o.id
				    FROM orders o
				    LEFT JOIN dispatch_jobs j ON j.order_id = o.id
				    WHERE o.payment_status = 'PAID'
				      AND o.status IN ('ACCEPTED', 'READY')
				      AND j.id IS NULL
				      AND NOT EXISTS (
				          SELECT 1 FROM rider_assignments a
				          WHERE a.order_id = o.id AND a.status = 'ACTIVE'
				      )
				    ORDER BY o.updated_at, o.id
				    LIMIT ?
				    FOR UPDATE OF o SKIP LOCKED
				) eligible
				ON CONFLICT (order_id) DO NOTHING
				""", Timestamp.from(now), Timestamp.from(now), limit);
	}

	public List<UUID> attemptedRiderIds(UUID dispatchJobId) {
		return jdbc.queryForList("SELECT rider_id FROM rider_offers WHERE dispatch_job_id = ?", UUID.class,
				dispatchJobId);
	}

	public int nextAttemptNumber(UUID dispatchJobId) {
		Integer next = jdbc.queryForObject(
				"SELECT coalesce(max(attempt_number), 0) + 1 FROM rider_offers WHERE dispatch_job_id = ?",
				Integer.class, dispatchJobId);
		return next == null ? 1 : next;
	}

	public boolean markOfferPending(UUID jobId, UUID leaseToken, Instant now) {
		return jdbc.update("""
				UPDATE dispatch_jobs
				SET status = 'OFFER_PENDING', next_attempt_at = NULL, lease_token = NULL, lease_until = NULL,
				    updated_at = ?
				WHERE id = ? AND lease_token = ? AND status = 'PROCESSING'
				  AND lease_until > clock_timestamp()
				""", Timestamp.from(now), jobId, leaseToken) == 1;
	}
}
