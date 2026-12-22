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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rider_offers")
public class RiderOffer {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false)
	private Order order;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "rider_id", nullable = false)
	private Rider rider;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "dispatch_job_id", nullable = false)
	private DispatchJob dispatchJob;

	@Column(name = "attempt_number", nullable = false)
	private int attemptNumber;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private OfferStatus status;

	@Column(name = "distance_meters", nullable = false)
	private double distanceMeters;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(name = "responded_at")
	private Instant respondedAt;

	protected RiderOffer() {
	}

	public RiderOffer(DispatchJob dispatchJob, Rider rider, int attemptNumber, double distanceMeters,
			Instant createdAt, Instant expiresAt) {
		if (attemptNumber <= 0) {
			throw new IllegalArgumentException("Attempt number must be positive");
		}
		if (distanceMeters < 0) {
			throw new IllegalArgumentException("Distance must be non-negative");
		}
		if (!expiresAt.isAfter(createdAt)) {
			throw new IllegalArgumentException("Offer must expire after it was created");
		}
		this.dispatchJob = dispatchJob;
		this.order = dispatchJob.getOrder();
		this.rider = rider;
		this.attemptNumber = attemptNumber;
		this.distanceMeters = distanceMeters;
		this.createdAt = createdAt;
		this.expiresAt = expiresAt;
		this.status = OfferStatus.PENDING;
	}

	@PrePersist
	void onCreate() {
		if (this.createdAt == null) {
			this.createdAt = Instant.now();
		}
	}

	public void markAccepted(Instant at) {
		if (status != OfferStatus.PENDING) {
			throw new IllegalStateException("Only pending offers can be accepted");
		}
		this.status = OfferStatus.ACCEPTED;
		this.respondedAt = at;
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

	public DispatchJob getDispatchJob() {
		return dispatchJob;
	}

	public int getAttemptNumber() {
		return attemptNumber;
	}

	public OfferStatus getStatus() {
		return status;
	}

	public double getDistanceMeters() {
		return distanceMeters;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public Instant getRespondedAt() {
		return respondedAt;
	}
}
