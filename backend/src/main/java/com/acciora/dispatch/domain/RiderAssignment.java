package com.acciora.dispatch.domain;

import com.acciora.order.domain.Order;
import com.acciora.rider.domain.Rider;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rider_assignments")
public class RiderAssignment {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false)
	private Order order;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "rider_id", nullable = false)
	private Rider rider;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "offer_id", nullable = false, unique = true)
	private RiderOffer offer;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private AssignmentStatus status;

	@Column(name = "assigned_at", nullable = false)
	private Instant assignedAt;

	@Column(name = "ended_at")
	private Instant endedAt;

	@Column(name = "termination_reason", length = 100)
	private String terminationReason;

	protected RiderAssignment() {
	}

	public RiderAssignment(Order order, Rider rider, RiderOffer offer, Instant assignedAt) {
		this.order = order;
		this.rider = rider;
		this.offer = offer;
		this.assignedAt = assignedAt;
		this.status = AssignmentStatus.ACTIVE;
	}

	public UUID getId() {
		return id;
	}

	public Order getOrder() {
		return order;
	}

	public Rider getRider() {
		return rider;
	}

	public RiderOffer getOffer() {
		return offer;
	}

	public AssignmentStatus getStatus() {
		return status;
	}

	public void terminate(AssignmentStatus terminalStatus, String reason, Instant at) {
		if (status != AssignmentStatus.ACTIVE) {
			throw new IllegalStateException("Only active assignments can be terminated");
		}
		this.status = terminalStatus;
		this.terminationReason = reason;
		this.endedAt = at;
	}

	public Instant getAssignedAt() {
		return assignedAt;
	}

	public Instant getEndedAt() {
		return endedAt;
	}

	public String getTerminationReason() {
		return terminationReason;
	}
}
