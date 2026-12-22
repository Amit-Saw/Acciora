package com.acciora.order.domain;

import com.acciora.customer.domain.Customer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "idempotency_keys")
public class IdempotencyRecord {

	@Id
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "customer_id", nullable = false)
	private Customer customer;

	@Column(nullable = false, length = 80)
	private String operation;

	@Column(name = "idempotency_key", nullable = false, length = 255)
	private String idempotencyKey;

	@Column(name = "request_hash", nullable = false, length = 64)
	private String requestHash;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "order_id")
	private Order order;

	@Column(name = "response_status")
	private Integer responseStatus;

	@Column(name = "response_body")
	private String responseBody;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected IdempotencyRecord() {
	}

	public IdempotencyRecord(UUID id, Customer customer, String operation, String idempotencyKey, String requestHash,
			Instant createdAt) {
		this.id = id;
		this.customer = customer;
		this.operation = operation;
		this.idempotencyKey = idempotencyKey;
		this.requestHash = requestHash;
		this.createdAt = createdAt;
	}

	public void complete(Order order, int responseStatus, String responseBody) {
		this.order = order;
		this.responseStatus = responseStatus;
		this.responseBody = responseBody;
	}

	public UUID getId() {
		return id;
	}

	public Customer getCustomer() {
		return customer;
	}

	public String getOperation() {
		return operation;
	}

	public String getIdempotencyKey() {
		return idempotencyKey;
	}

	public String getRequestHash() {
		return requestHash;
	}

	public Order getOrder() {
		return order;
	}

	public Integer getResponseStatus() {
		return responseStatus;
	}

	public String getResponseBody() {
		return responseBody;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
