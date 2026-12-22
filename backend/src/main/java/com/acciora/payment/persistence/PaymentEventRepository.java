package com.acciora.payment.persistence;

import com.acciora.payment.domain.PaymentEvent;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, UUID> {

	/**
	 * Conflict-safe claim of an external event identifier. A conflicting insert
	 * waits for the competing transaction to commit or roll back.
	 */
	@Modifying
	@Query(value = """
			INSERT INTO payment_events
			(id, external_event_id, order_id, event_type, payload_hash, processing_status, received_at)
			VALUES (:id, :externalEventId, :orderId, :eventType, :payloadHash, 'PROCESSING', :receivedAt)
			ON CONFLICT (external_event_id) DO NOTHING
			""", nativeQuery = true)
	int tryInsert(@Param("id") UUID id, @Param("externalEventId") String externalEventId,
			@Param("orderId") UUID orderId, @Param("eventType") String eventType,
			@Param("payloadHash") String payloadHash, @Param("receivedAt") Instant receivedAt);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from PaymentEvent e where e.externalEventId = :externalEventId")
	Optional<PaymentEvent> findByExternalEventIdForUpdate(@Param("externalEventId") String externalEventId);
}
