package com.acciora.order.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "order_status_history")
public class OrderStatusHistory {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false)
	private Order order;

	@Enumerated(EnumType.STRING)
	@Column(name = "previous_status", length = 30)
	private OrderStatus previousStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "new_status", nullable = false, length = 30)
	private OrderStatus newStatus;

	@Column(name = "actor_user_id")
	private UUID actorUserId;

	@Column(length = 500)
	private String reason;

	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;

	protected OrderStatusHistory() {
	}

	public OrderStatusHistory(Order order, OrderStatus previousStatus, OrderStatus newStatus, UUID actorUserId,
			String reason) {
		this.order = order;
		this.previousStatus = previousStatus;
		this.newStatus = newStatus;
		this.actorUserId = actorUserId;
		this.reason = reason;
	}

	public OrderStatusHistory(Order order, OrderStatus previousStatus, OrderStatus newStatus, UUID actorUserId,
			String reason, Instant occurredAt) {
		this(order, previousStatus, newStatus, actorUserId, reason);
		this.occurredAt = occurredAt;
	}

	@PrePersist
	void onCreate() {
		if (this.occurredAt == null) {
			this.occurredAt = Instant.now();
		}
	}

	public UUID getId() {
		return id;
	}

	public Order getOrder() {
		return order;
	}

	public OrderStatus getPreviousStatus() {
		return previousStatus;
	}

	public OrderStatus getNewStatus() {
		return newStatus;
	}

	public UUID getActorUserId() {
		return actorUserId;
	}

	public String getReason() {
		return reason;
	}

	public Instant getOccurredAt() {
		return occurredAt;
	}

}
