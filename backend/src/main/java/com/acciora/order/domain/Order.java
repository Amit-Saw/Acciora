package com.acciora.order.domain;

import com.acciora.customer.domain.Customer;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.auth.domain.Role;
import com.acciora.shared.error.BusinessConflictException;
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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class Order {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "customer_id", nullable = false)
	private Customer customer;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "restaurant_id", nullable = false)
	private Restaurant restaurant;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private OrderStatus status;

	@Enumerated(EnumType.STRING)
	@Column(name = "payment_status", nullable = false, length = 30)
	private PaymentStatus paymentStatus;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal total;

	@Column(nullable = false, length = 3)
	private String currency;

	@Column(name = "delivery_latitude", nullable = false)
	private double deliveryLatitude;

	@Column(name = "delivery_longitude", nullable = false)
	private double deliveryLongitude;

	@Column(name = "delivery_address", length = 500)
	private String deliveryAddress;

	@Column(name = "pickup_latitude", nullable = false)
	private double pickupLatitude;

	@Column(name = "pickup_longitude", nullable = false)
	private double pickupLongitude;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Column(name = "accepted_at")
	private Instant acceptedAt;

	@Column(name = "ready_at")
	private Instant readyAt;

	@Column(name = "picked_up_at")
	private Instant pickedUpAt;

	@Column(name = "delivered_at")
	private Instant deliveredAt;

	@Column(name = "cancelled_at")
	private Instant cancelledAt;

	@Column(name = "cancellation_reason", length = 500)
	private String cancellationReason;

	@Version
	@Column(nullable = false)
	private long version;

	protected Order() {
	}

	public Order(Customer customer, Restaurant restaurant, BigDecimal total, String currency,
			double deliveryLatitude, double deliveryLongitude, String deliveryAddress) {
		validateCoordinates(deliveryLatitude, deliveryLongitude);
		this.customer = customer;
		this.restaurant = restaurant;
		this.total = normalizeTotal(total);
		this.currency = normalizeCurrency(currency);
		this.deliveryLatitude = deliveryLatitude;
		this.deliveryLongitude = deliveryLongitude;
		this.deliveryAddress = deliveryAddress;
		// Pickup is an order-time snapshot; later restaurant changes must not alter it.
		this.pickupLatitude = restaurant.getLatitude();
		this.pickupLongitude = restaurant.getLongitude();
		this.status = OrderStatus.PLACED;
		this.paymentStatus = PaymentStatus.PENDING;
	}

	private static BigDecimal normalizeTotal(BigDecimal total) {
		if (total == null || total.signum() < 0) {
			throw new IllegalArgumentException("Order total must be non-negative");
		}
		if (total.stripTrailingZeros().scale() > 2) {
			throw new IllegalArgumentException("Order total must have at most two decimal places");
		}
		return total.setScale(2);
	}

	private static String normalizeCurrency(String currency) {
		if (currency == null || !currency.matches("[A-Za-z]{3}")) {
			throw new IllegalArgumentException("Currency must be a three-letter code");
		}
		return currency.toUpperCase(java.util.Locale.ROOT);
	}

	private static void validateCoordinates(double latitude, double longitude) {
		if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
			throw new IllegalArgumentException("Latitude must be finite and between -90 and 90");
		}
		if (!Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
			throw new IllegalArgumentException("Longitude must be finite and between -180 and 180");
		}
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
	}

	/**
	 * Caller must hold the order lock and establish ownership before invoking.
	 * Rider transitions additionally require validated assignment coordination.
	 */
	public void transitionTo(OrderStatus target, Role role, Instant occurredAt, String reason) {
		if (!OrderTransitionPolicy.permits(status, target, role)) {
			throw new BusinessConflictException("INVALID_ORDER_TRANSITION",
					"The requested order transition is not permitted.");
		}
		if (target == OrderStatus.ACCEPTED && paymentStatus != PaymentStatus.PAID) {
			throw new BusinessConflictException("PAYMENT_REQUIRED", "Verified payment is required before acceptance.");
		}
		switch (target) {
			case ACCEPTED -> acceptedAt = occurredAt;
			case READY -> readyAt = occurredAt;
			case PICKED_UP -> pickedUpAt = occurredAt;
			case DELIVERED -> deliveredAt = occurredAt;
			case CANCELLED -> {
				cancelledAt = occurredAt;
				cancellationReason = reason;
			}
			default -> throw new BusinessConflictException("ORDER_NOT_ASSIGNABLE",
					"This transition requires active assignment coordination.");
		}
		status = target;
		updatedAt = occurredAt;
	}

	/**
	 * Records verified external payment. It never changes fulfillment status, so a
	 * cancelled order stays cancelled while the payment remains observable.
	 */
	public void confirmPayment(Instant occurredAt) {
		this.paymentStatus = PaymentStatus.PAID;
		this.updatedAt = occurredAt;
	}

	@PreUpdate
	void onUpdate() {
		this.updatedAt = Instant.now();
	}

	public UUID getId() {
		return id;
	}

	public Customer getCustomer() {
		return customer;
	}

	public Restaurant getRestaurant() {
		return restaurant;
	}

	public OrderStatus getStatus() {
		return status;
	}

	public PaymentStatus getPaymentStatus() {
		return paymentStatus;
	}

	public BigDecimal getTotal() {
		return total;
	}

	public String getCurrency() {
		return currency;
	}

	public double getDeliveryLatitude() {
		return deliveryLatitude;
	}

	public double getDeliveryLongitude() {
		return deliveryLongitude;
	}

	public String getDeliveryAddress() {
		return deliveryAddress;
	}

	public double getPickupLatitude() {
		return pickupLatitude;
	}

	public double getPickupLongitude() {
		return pickupLongitude;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public Instant getAcceptedAt() {
		return acceptedAt;
	}

	public Instant getReadyAt() {
		return readyAt;
	}

	public Instant getPickedUpAt() {
		return pickedUpAt;
	}

	public Instant getDeliveredAt() {
		return deliveredAt;
	}

	public Instant getCancelledAt() {
		return cancelledAt;
	}

	public String getCancellationReason() {
		return cancellationReason;
	}

	public long getVersion() {
		return version;
	}

}
