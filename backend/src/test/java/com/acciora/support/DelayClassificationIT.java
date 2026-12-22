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
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.support.delay.DelayClassificationService;
import com.acciora.support.delay.DelayReason;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@Transactional
class DelayClassificationIT extends IntegrationTestSupport {

	@Autowired private DelayClassificationService classification;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private RiderRepository riders;
	@Autowired private OrderRepository orders;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderOfferRepository offers;
	@Autowired private RiderAssignmentRepository assignments;

	private Customer customer;
	private Restaurant restaurant;

	@BeforeEach
	void setUp() {
		User buyer = users.save(new User("delay-buyer@example.com", "unused", Role.CUSTOMER, true));
		customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("delay-owner@example.com", "unused", Role.RESTAURANT, true));
		restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
	}

	@Test
	void shouldClassifyAssignedRiderWithoutLocationAsOffline() {
		Order order = acceptedOrder();
		Rider rider = riders.saveAndFlush(new Rider(
				users.save(new User("delay-rider@example.com", "unused", Role.RIDER, true)), "Rider", 2));
		DispatchJob job = jobs.saveAndFlush(new DispatchJob(order));
		RiderOffer offer = offers.saveAndFlush(new RiderOffer(job, rider, 1, 100.0, Instant.now(),
				Instant.now().plusSeconds(30)));
		assignments.saveAndFlush(new RiderAssignment(order, rider, offer, Instant.now()));

		var result = classification.classifyOrder(order.getId());

		assertEquals(DelayReason.RIDER_OFFLINE, result.primaryReason());
	}

	@Test
	void shouldReturnNoDelayForFreshAcceptedOrder() {
		Order order = acceptedOrder();
		jobs.saveAndFlush(new DispatchJob(order));

		var result = classification.classifyOrder(order.getId());

		assertFalse(result.delayed());
		assertEquals(DelayReason.NONE, result.primaryReason());
	}

	private Order acceptedOrder() {
		Order order = orders.saveAndFlush(
				new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		order.confirmPayment(Instant.now());
		order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
		return orders.saveAndFlush(order);
	}
}
