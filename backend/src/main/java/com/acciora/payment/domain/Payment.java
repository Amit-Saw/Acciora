package com.acciora.payment.domain;

import com.acciora.order.domain.Order;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class Payment {

	public static final String SUCCEEDED = "SUCCEEDED";

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	// One successful payment record per order is guaranteed by the database unique constraint.
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false, unique = true)
	private Order order;

	@Column(name = "external_event_id", nullable = false, unique = true, length = 255)
	private String externalEventId;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal amount;

	@Column(nullable = false, length = 3)
	private String currency;

	@Column(nullable = false, length = 30)
	private String status;

	@Column(name = "confirmed_at", nullable = false)
	private Instant confirmedAt;
	protected Payment() {
	}

	public Payment(Order order, String externalEventId, BigDecimal amount, String currency, Instant confirmedAt) {
		this.order = order;
		this.externalEventId = externalEventId;
		this.amount = amount;
		this.currency = currency;
		this.status = SUCCEEDED;
		this.confirmedAt = confirmedAt;
	}

	public UUID getId() {
		return id;
	}

	public Order getOrder() {
		return order;
	}

	public String getExternalEventId() {
		return externalEventId;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public String getCurrency() {
		return currency;
	}

	public String getStatus() {
		return status;
	}

	public Instant getConfirmedAt() {
		return confirmedAt;
	}
}
