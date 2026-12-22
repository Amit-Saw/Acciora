package com.acciora.rider.domain;

import com.acciora.auth.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "riders")
public class Rider {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private User user;

	@Column(name = "display_name", nullable = false, length = 120)
	private String displayName;

	@Column(nullable = false)
	private int capacity;

	@Column(name = "active_assignments", nullable = false)
	private int activeAssignments;

	@Column(nullable = false)
	private boolean available;

	@Column(nullable = false)
	private boolean enabled;

	@Version
	@Column(nullable = false)
	private long version;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Rider() {
	}

	public Rider(User user, String displayName, int capacity) {
		if (capacity <= 0) {
			throw new IllegalArgumentException("Rider capacity must be positive");
		}
		this.user = user;
		this.displayName = displayName;
		this.capacity = capacity;
		this.activeAssignments = 0;
		this.available = false;
		this.enabled = true;
	}

	public void setActiveAssignments(int activeAssignments) {
		if (activeAssignments < 0 || activeAssignments > capacity) {
			throw new IllegalArgumentException("activeAssignments must be between 0 and capacity");
		}
		this.activeAssignments = activeAssignments;
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		this.updatedAt = Instant.now();
	}

	public UUID getId() {
		return id;
	}

	public User getUser() {
		return user;
	}

	public String getDisplayName() {
		return displayName;
	}

	public int getCapacity() {
		return capacity;
	}

	public int getActiveAssignments() {
		return activeAssignments;
	}

	public boolean isAvailable() {
		return available;
	}

	public void updateAvailability(boolean available) {
		this.available = available;
	}

	public void consumeCapacity() {
		if (activeAssignments >= capacity) {
			throw new com.acciora.shared.error.BusinessConflictException("RIDER_CAPACITY_EXCEEDED",
					"The rider has no remaining capacity.");
		}
		this.activeAssignments++;
	}

	public void releaseCapacity() {
		if (activeAssignments <= 0) {
			throw new IllegalStateException("Rider capacity cannot be released below zero");
		}
		this.activeAssignments--;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void disable() {
		this.enabled = false;
	}

	public long getVersion() {
		return version;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
