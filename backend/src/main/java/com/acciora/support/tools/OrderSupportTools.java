package com.acciora.support.tools;

import com.acciora.auth.domain.Role;
import com.acciora.dispatch.domain.AssignmentStatus;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.OfferStatus;
import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.order.application.OrderAccessPolicy;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.payment.domain.Payment;
import com.acciora.payment.persistence.PaymentRepository;
import com.acciora.rider.location.RiderLocation;
import com.acciora.rider.location.RiderLocationProperties;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.shared.error.ForbiddenOperationException;
import com.acciora.shared.error.ResourceNotFoundException;
import com.acciora.support.delay.DelayClassificationService;
import com.acciora.support.delay.DelayResult;
import com.acciora.support.tools.dto.DelayedOrderSummary;
import com.acciora.support.tools.dto.DispatchStatusView;
import com.acciora.support.tools.dto.OrderDetailsView;
import com.acciora.support.tools.dto.PaymentStatusView;
import com.acciora.support.tools.dto.RiderTrackingView;
import com.acciora.tracking.EtaCalculator;
import com.acciora.tracking.EtaEstimate;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read-only capabilities exposed to AI support. Every method takes an
 * immutable {@link SupportContext} resolved from the authenticated principal;
 * the model supplies only resource identifiers, never identity or role.
 */
@Service
@Transactional(readOnly = true)
public class OrderSupportTools {

	private static final int MAX_DELAYED_ORDERS = 50;

	private final OrderRepository orders;

	private final PaymentRepository payments;

	private final DispatchJobRepository jobs;

	private final RiderOfferRepository offers;

	private final RiderAssignmentRepository assignments;

	private final RiderLocationStore locations;

	private final RiderLocationProperties locationProperties;

	private final EtaCalculator etaCalculator;

	private final DelayClassificationService delayClassification;

	private final OrderAccessPolicy accessPolicy;

	private final Clock clock;

	public OrderSupportTools(OrderRepository orders, PaymentRepository payments, DispatchJobRepository jobs,
			RiderOfferRepository offers, RiderAssignmentRepository assignments, RiderLocationStore locations,
			RiderLocationProperties locationProperties, EtaCalculator etaCalculator,
			DelayClassificationService delayClassification, OrderAccessPolicy accessPolicy, Clock clock) {
		this.orders = orders;
		this.payments = payments;
		this.jobs = jobs;
		this.offers = offers;
		this.assignments = assignments;
		this.locations = locations;
		this.locationProperties = locationProperties;
		this.etaCalculator = etaCalculator;
		this.delayClassification = delayClassification;
		this.accessPolicy = accessPolicy;
		this.clock = clock;
	}

	public OrderDetailsView getOrderDetails(SupportContext context, UUID orderId) {
		Order order = authorizedOrder(context, orderId);
		return OrderDetailsView.from(order);
	}

	public PaymentStatusView getPaymentStatus(SupportContext context, UUID orderId) {
		Order order = authorizedOrder(context, orderId);
		Payment payment = payments.findByOrderId(orderId).orElse(null);
		return new PaymentStatusView(order.getId(), order.getPaymentStatus().name(), order.getTotal(),
				order.getCurrency(), (payment == null) ? null : payment.getConfirmedAt());
	}

	public DispatchStatusView getDispatchStatus(SupportContext context, UUID orderId) {
		authorizedOrder(context, orderId);
		DispatchJob job = jobs.findByOrderId(orderId).orElse(null);
		RiderOffer pendingOffer = offers.findByOrderIdAndStatus(orderId, OfferStatus.PENDING).orElse(null);
		RiderAssignment assignment = assignments
				.findByOrderIdAndStatus(orderId, AssignmentStatus.ACTIVE).orElse(null);

		return new DispatchStatusView(orderId, (job == null) ? null : job.getStatus().name(),
				(job == null) ? 0 : job.getAttemptCount(), (job == null) ? null : job.getNextAttemptAt(),
				(job == null) ? null : job.getLastFailureReason(),
				(pendingOffer == null) ? null : pendingOffer.getId(),
				(pendingOffer == null) ? null : pendingOffer.getExpiresAt(),
				(assignment == null) ? null : assignment.getId(),
				(assignment == null) ? null : assignment.getRider().getId(),
				(assignment == null) ? null : assignment.getAssignedAt());
	}

	public RiderTrackingView getRiderTracking(SupportContext context, UUID orderId) {
		authorizedOrder(context, orderId);
		RiderAssignment assignment = assignments
				.findByOrderIdAndStatus(orderId, AssignmentStatus.ACTIVE).orElse(null);
		if (assignment == null) {
			return new RiderTrackingView(orderId, null, null, null, null, false);
		}
		RiderLocation location = locations.find(assignment.getRider().getId()).orElse(null);
		boolean online = location != null && Duration.between(location.updatedAt(), clock.instant())
				.getSeconds() < locationProperties.offlineThresholdSeconds();
		return new RiderTrackingView(orderId, assignment.getRider().getId(),
				(location == null) ? null : location.latitude(),
				(location == null) ? null : location.longitude(),
				(location == null) ? null : location.updatedAt(), online);
	}

	public EtaEstimate getDeliveryEstimate(SupportContext context, UUID orderId) {
		Order order = authorizedOrder(context, orderId);
		RiderAssignment assignment = assignments
				.findByOrderIdAndStatus(orderId, AssignmentStatus.ACTIVE).orElse(null);
		RiderLocation location = (assignment == null) ? null
				: locations.find(assignment.getRider().getId()).orElse(null);
		return etaCalculator.calculate(order, location, clock.instant());
	}

	public DelayResult getDelayClassification(SupportContext context, UUID orderId) {
		authorizedOrder(context, orderId);
		return delayClassification.classifyOrder(orderId);
	}

	public List<DelayedOrderSummary> listDelayedOrders(SupportContext context, int limit) {
		if (context.role() != Role.ADMIN) {
			throw new ForbiddenOperationException("Operational delay analysis requires an administrator.");
		}
		int bounded = Math.min(Math.max(limit, 1), MAX_DELAYED_ORDERS);
		List<Order> active = orders.findAll((root, query, criteriaBuilder) -> root.get("status")
				.in(OrderStatus.PLACED, OrderStatus.ACCEPTED, OrderStatus.READY, OrderStatus.PICKED_UP),
				PageRequest.of(0, bounded)).getContent();

		return active.stream().map(order -> {
			DelayResult result = delayClassification.classifyOrder(order.getId());
			return new DelayedOrderSummary(order.getId(), order.getStatus().name(),
					result.primaryReason().name(),
					result.supportingReasons().stream().map(Enum::name).toList(), result.evaluatedAt());
		}).filter(summary -> !"NONE".equals(summary.primaryReason())
				&& !"INSUFFICIENT_DATA".equals(summary.primaryReason())).toList();
	}

	private Order authorizedOrder(SupportContext context, UUID orderId) {
		Order order = orders.findById(orderId).orElseThrow(this::notFound);
		if (!accessPolicy.canAccess(order, context.userId(), context.role())) {
			throw notFound();
		}
		return order;
	}

	private ResourceNotFoundException notFound() {
		return new ResourceNotFoundException("ORDER_NOT_FOUND", "The requested order does not exist.");
	}
}
