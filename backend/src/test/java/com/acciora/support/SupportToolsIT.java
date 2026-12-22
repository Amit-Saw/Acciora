package com.acciora.support;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.payment.domain.Payment;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.support.tools.OrderSupportTools;
import com.acciora.support.tools.SupportContext;
import com.acciora.shared.error.ForbiddenOperationException;
import com.acciora.shared.error.ResourceNotFoundException;
import com.acciora.testsupport.IntegrationTestSupport;
import com.acciora.tracking.EtaAvailability;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@Transactional
class SupportToolsIT extends IntegrationTestSupport {

	@Autowired private OrderSupportTools tools;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private RiderRepository riders;
	@Autowired private OrderRepository orders;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderOfferRepository offers;
	@Autowired private RiderAssignmentRepository assignments;
	@Autowired private RiderLocationStore locations;
	@Autowired private com.acciora.payment.persistence.PaymentRepository payments;

	private SupportContext customerContext;
	private SupportContext otherCustomerContext;
	private SupportContext riderContext;
	private SupportContext strangerRiderContext;
	private SupportContext adminContext;
	private Order order;
	private Rider rider;

	@BeforeEach
	void setUp() {
		User buyer = users.save(new User("tools-buyer@example.com", "unused", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User otherBuyer = users.save(new User("tools-other@example.com", "unused", Role.CUSTOMER, true));
		Customer otherCustomer = customers.save(new Customer(otherBuyer, "Other"));
		User owner = users.save(new User("tools-owner@example.com", "unused", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
		User riderUser = users.save(new User("tools-rider@example.com", "unused", Role.RIDER, true));
		rider = riders.saveAndFlush(new Rider(riderUser, "Rider", 2));
		User strangerUser = users.save(new User("tools-stranger@example.com", "unused", Role.RIDER, true));
		Rider stranger = riders.saveAndFlush(new Rider(strangerUser, "Stranger", 2));
		User admin = users.save(new User("tools-admin@example.com", "unused", Role.ADMIN, true));

		order = orders.saveAndFlush(new Order(customer, restaurant, new BigDecimal("120.00"), "INR", 21.2, 79.2,
				null));
		order.confirmPayment(Instant.now());
		order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
		orders.saveAndFlush(order);
		DispatchJob job = jobs.saveAndFlush(new DispatchJob(order));
		RiderOffer offer = offers.saveAndFlush(new RiderOffer(job, rider, 1, 100.0, Instant.now(),
				Instant.now().plusSeconds(30)));
		assignments.saveAndFlush(new RiderAssignment(order, rider, offer, Instant.now()));
		locations.update(rider.getId(), 21.1460, 79.0890, null, Duration.ofSeconds(60));

		customerContext = new SupportContext(buyer.getId(), Role.CUSTOMER, customer.getId());
		otherCustomerContext = new SupportContext(otherBuyer.getId(), Role.CUSTOMER, otherCustomer.getId());
		riderContext = new SupportContext(riderUser.getId(), Role.RIDER, rider.getId());
		strangerRiderContext = new SupportContext(strangerUser.getId(), Role.RIDER, stranger.getId());
		adminContext = new SupportContext(admin.getId(), Role.ADMIN, admin.getId());
	}

	@Test
	void shouldReturnActualOrderAndPaymentInformation() {
		var details = tools.getOrderDetails(customerContext, order.getId());
		assertEquals(order.getId(), details.orderId());
		assertEquals("ACCEPTED", details.status());
		assertEquals("PAID", details.paymentStatus());
		assertEquals(0, new BigDecimal("120.00").compareTo(details.total()));
		assertNotNull(details.acceptedAt());

		var payment = tools.getPaymentStatus(customerContext, order.getId());
		assertEquals("PAID", payment.paymentStatus());
		assertEquals(0, new BigDecimal("120.00").compareTo(payment.orderTotal()));
		assertEquals("INR", payment.currency());
	}

	@Test
	void shouldConcealOrdersFromUnrelatedActors() {
		for (SupportContext context : new SupportContext[] {otherCustomerContext, strangerRiderContext}) {
			assertThrows(ResourceNotFoundException.class,
					() -> tools.getOrderDetails(context, order.getId()));
			assertThrows(ResourceNotFoundException.class,
					() -> tools.getPaymentStatus(context, order.getId()));
			assertThrows(ResourceNotFoundException.class,
					() -> tools.getDispatchStatus(context, order.getId()));
			assertThrows(ResourceNotFoundException.class,
					() -> tools.getRiderTracking(context, order.getId()));
			assertThrows(ResourceNotFoundException.class,
					() -> tools.getDeliveryEstimate(context, order.getId()));
			assertThrows(ResourceNotFoundException.class,
					() -> tools.getDelayClassification(context, order.getId()));
		}
	}

	@Test
	void shouldExposeDispatchAndTrackingToAssignedRider() {
		var dispatch = tools.getDispatchStatus(riderContext, order.getId());
		assertEquals(rider.getId(), dispatch.assignedRiderId());
		assertNotNull(dispatch.activeAssignmentId());

		var tracking = tools.getRiderTracking(riderContext, order.getId());
		assertEquals(rider.getId(), tracking.riderId());
		assertEquals(21.1460, tracking.lat(), 0.000001);
		assertTrue(tracking.online());
	}

	@Test
	void shouldReturnEtaAndDelayForAuthorizedActor() {
		var eta = tools.getDeliveryEstimate(customerContext, order.getId());
		assertEquals(EtaAvailability.AVAILABLE, eta.availability());
		assertNotNull(eta.minutes());

		var delay = tools.getDelayClassification(customerContext, order.getId());
		assertNotNull(delay.primaryReason());
		assertNotNull(delay.evaluatedAt());
	}

	@Test
	void shouldRestrictDelayedOrderListingToAdministrators() {
		assertThrows(ForbiddenOperationException.class, () -> tools.listDelayedOrders(customerContext, 10));
		assertDoesNotThrow(() -> tools.listDelayedOrders(adminContext, 10_000));
	}

	@Test
	void shouldReportNoRiderForUnassignedOrderTracking() {
		jdbcTerminateAssignment();

		var tracking = tools.getRiderTracking(customerContext, order.getId());
		assertNull(tracking.riderId());
		assertFalse(tracking.online());
	}

	@Test
	void shouldReturnNullDispatchFieldsWithoutJob() {
		Order placed = orders.saveAndFlush(new Order(order.getCustomer(), order.getRestaurant(),
				BigDecimal.TEN, "INR", 21.2, 79.2, null));

		var dispatch = tools.getDispatchStatus(customerContext, placed.getId());

		assertNull(dispatch.jobStatus());
		assertNull(dispatch.pendingOfferId());
		assertNull(dispatch.activeAssignmentId());
		assertEquals(0, dispatch.attempts());
	}

	@Test
	void shouldReportOfflineWhenAssignedRiderHasNoLocation() {
		locations.remove(rider.getId());

		var tracking = tools.getRiderTracking(customerContext, order.getId());

		assertEquals(rider.getId(), tracking.riderId());
		assertNull(tracking.lat());
		assertFalse(tracking.online());
	}

	@Test
	void shouldReportConfirmedPaymentTimestamp() {
		Payment payment = payments.saveAndFlush(new Payment(order, "support-tool-event",
				new BigDecimal("120.00"), "INR", Instant.now()));

		var view = tools.getPaymentStatus(customerContext, order.getId());

		assertEquals(payment.getConfirmedAt(), view.confirmedAt());
	}

	private void jdbcTerminateAssignment() {
		assignments.findByOrderIdAndStatus(order.getId(),
				com.acciora.dispatch.domain.AssignmentStatus.ACTIVE).ifPresent(assignment -> {
					assignment.terminate(com.acciora.dispatch.domain.AssignmentStatus.COMPLETED, "TEST", Instant.now());
					assignments.saveAndFlush(assignment);
				});
	}
}
