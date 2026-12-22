package com.acciora.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_events")
public class PaymentEvent {

	public static final String PROCESSED = "PROCESSED";
	public static final String IGNORED = "IGNORED";

	@Id
	private UUID id;

	@Column(name = "external_event_id", nullable = false, unique = true, length = 255)
	private String externalEventId;

	@Column(name = "order_id")
	private UUID orderId;

	@Column(name = "event_type", nullable = false, length = 100)
	private String eventType;

	@Column(name = "payload_hash", nullable = false, length = 64)
	private String payloadHash;

	@Column(name = "processing_status", nullable = false, length = 30)
	private String processingStatus;

	@Column(name = "failure_reason", length = 250)
	private String failureReason;

	@Column(name = "received_at", nullable = false)
	private Instant receivedAt;

	@Column(name = "processed_at")
	private Instant processedAt;

	protected PaymentEvent() {
	}

	public void markProcessed(Instant at) {
		this.processingStatus = PROCESSED;
		this.processedAt = at;
	}

	public void markIgnored(Instant at) {
		this.processingStatus = IGNORED;
		this.processedAt = at;
	}

	public UUID getId() {
		return id;
	}

	public String getExternalEventId() {
		return externalEventId;
	}

	public UUID getOrderId() {
		return orderId;
	}

	public String getEventType() {
		return eventType;
	}

	public String getPayloadHash() {
		return payloadHash;
	}

	public String getProcessingStatus() {
		return processingStatus;
	}

	public Instant getReceivedAt() {
		return receivedAt;
	}
}
