package com.acciora.order.persistence;

import com.acciora.order.domain.IdempotencyRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, UUID> {

	/**
	 * Conflict-safe claim of an idempotency key. Returns 1 when this transaction
	 * created the record, 0 when an existing record is present. PostgreSQL makes a
	 * conflicting insert wait for the competing transaction to commit or roll back.
	 */
	@Modifying
	@Query(value = """
			INSERT INTO idempotency_keys (id, customer_id, operation, idempotency_key, request_hash, created_at)
			VALUES (:id, :customerId, :operation, :idempotencyKey, :requestHash, :createdAt)
			ON CONFLICT (customer_id, operation, idempotency_key) DO NOTHING
			""", nativeQuery = true)
	int tryInsert(@Param("id") UUID id, @Param("customerId") UUID customerId,
			@Param("operation") String operation, @Param("idempotencyKey") String idempotencyKey,
			@Param("requestHash") String requestHash, @Param("createdAt") Instant createdAt);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select r from IdempotencyRecord r
			where r.customer.id = :customerId
			  and r.operation = :operation
			  and r.idempotencyKey = :idempotencyKey
			""")
	Optional<IdempotencyRecord> findByScopeForUpdate(@Param("customerId") UUID customerId,
			@Param("operation") String operation, @Param("idempotencyKey") String idempotencyKey);

}
