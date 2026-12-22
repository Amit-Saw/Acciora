package com.acciora.dispatch;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.domain.DispatchJob;
import com.acciora.dispatch.domain.DispatchJobStatus;
import com.acciora.dispatch.domain.OfferStatus;
import com.acciora.dispatch.domain.RiderAssignment;
import com.acciora.dispatch.domain.RiderOffer;
import com.acciora.dispatch.persistence.DispatchJobRepository;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.dispatch.persistence.RiderOfferRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@Transactional
class DispatchPersistenceIT extends IntegrationTestSupport {

	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private RiderRepository riders;
	@Autowired private OrderRepository orders;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderOfferRepository offers;
	@Autowired private RiderAssignmentRepository assignments;
	@Autowired private JdbcTemplate jdbc;

	private Order order;
	private Rider rider;

	@BeforeEach
	void setUp() {
		User buyer = users.save(new User("dispatch-buyer@example.com", "hash", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User owner = users.save(new User("dispatch-owner@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1, 79.1, null));
		User riderUser = users.save(new User("dispatch-rider@example.com", "hash", Role.RIDER, true));
		rider = riders.save(new Rider(riderUser, "Rider", 2));
		order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
	}

	@Test
	void shouldPersistJobOfferAndAssignmentTogether() {
		Instant now = Instant.now();
		DispatchJob job = jobs.saveAndFlush(new DispatchJob(order));
		RiderOffer offer = offers.saveAndFlush(new RiderOffer(job, rider, 1, 850.0, now, now.plusSeconds(30)));
		RiderAssignment assignment = assignments.saveAndFlush(new RiderAssignment(order, rider, offer, now));

		DispatchJob storedJob = jobs.findById(job.getId()).orElseThrow();
		assertEquals(DispatchJobStatus.PENDING, storedJob.getStatus());
		assertEquals(0, storedJob.getAttemptCount());
		assertNotNull(storedJob.getCreatedAt());
		assertNotNull(storedJob.getUpdatedAt());
		assertEquals(order.getId(), storedJob.getOrder().getId());
		assertEquals(OfferStatus.PENDING, offers.findById(offer.getId()).orElseThrow().getStatus());
		assertEquals(offer.getId(), assignments.findById(assignment.getId()).orElseThrow().getOffer().getId());
	}

	@Test
	void shouldRejectSecondActiveAssignmentForSameOrder() {
		Instant now = Instant.now();
		DispatchJob job = jobs.saveAndFlush(new DispatchJob(order));
		RiderOffer first = offers.saveAndFlush(new RiderOffer(job, rider, 1, 100.0, now, now.plusSeconds(30)));
		first.markAccepted(now);
		offers.saveAndFlush(first);
		assignments.saveAndFlush(new RiderAssignment(order, rider, first, now));
		RiderOffer second = offers.saveAndFlush(new RiderOffer(job, rider, 2, 100.0, now, now.plusSeconds(30)));

		assertThrows(DataIntegrityViolationException.class,
				() -> assignments.saveAndFlush(new RiderAssignment(order, rider, second, now)));
	}

	@Test
	void shouldRejectSecondPendingOfferForSameOrder() {
		Instant now = Instant.now();
		DispatchJob job = jobs.saveAndFlush(new DispatchJob(order));
		offers.saveAndFlush(new RiderOffer(job, rider, 1, 100.0, now, now.plusSeconds(30)));

		assertThrows(DataIntegrityViolationException.class,
				() -> offers.saveAndFlush(new RiderOffer(job, rider, 2, 100.0, now, now.plusSeconds(30))));
	}

	@Test
	void shouldRejectDuplicateAttemptNumberPerJob() {
		Instant now = Instant.now();
		DispatchJob job = jobs.saveAndFlush(new DispatchJob(order));
		offers.saveAndFlush(new RiderOffer(job, rider, 1, 100.0, now, now.plusSeconds(30)));

		assertThrows(DataIntegrityViolationException.class,
				() -> offers.saveAndFlush(new RiderOffer(job, rider, 1, 100.0, now, now.plusSeconds(30))));
	}

	@Test
	void shouldRejectAssignmentReferencingUnknownOffer() {
		assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("""
				INSERT INTO rider_assignments (id, order_id, rider_id, offer_id, status, assigned_at)
				VALUES (gen_random_uuid(), ?, ?, gen_random_uuid(), 'ACTIVE', now())
				""", order.getId(), rider.getId()));
	}

	@Test
	void shouldRejectSecondDispatchJobForSameOrder() {
		jobs.saveAndFlush(new DispatchJob(order));

		assertThrows(DataIntegrityViolationException.class, () -> jobs.saveAndFlush(new DispatchJob(order)));
	}
}
