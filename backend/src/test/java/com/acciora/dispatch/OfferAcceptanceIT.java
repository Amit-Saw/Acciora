package com.acciora.dispatch;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.dispatch.domain.DispatchJob;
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
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class OfferAcceptanceIT extends IntegrationTestSupport {

	private static final String PASSWORD = "A-strong-passw0rd!";

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private RiderRepository riders;
	@Autowired private OrderRepository orders;
	@Autowired private DispatchJobRepository jobs;
	@Autowired private RiderOfferRepository offers;
	@Autowired private RiderAssignmentRepository assignments;
	@Autowired private RiderLocationStore locations;
	@Autowired private PasswordEncoder passwordEncoder;
	@Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;
	@Autowired private jakarta.persistence.EntityManager entityManager;

	private Rider rider;
	private Rider otherRider;
	private String riderToken;
	private String otherRiderToken;
	private String customerToken;
	private Order order;
	private DispatchJob job;
	private RiderOffer offer;

	@BeforeEach
	void setUp() throws Exception {
		rider = createRider("accept-rider@example.com", "Accept Rider", 2);
		riderToken = login("accept-rider@example.com");
		otherRider = createRider("accept-other@example.com", "Other Rider", 2);
		otherRiderToken = login("accept-other@example.com");
		User customerUser = users.save(new User("accept-customer@example.com", passwordEncoder.encode(PASSWORD),
				Role.CUSTOMER, true));
		com.acciora.customer.domain.Customer customer = customers.save(new Customer(customerUser, "Customer"));
		customerToken = login("accept-customer@example.com");
		User owner = users.save(new User("accept-owner@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
		order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		order.confirmPayment(Instant.now());
		order.transitionTo(OrderStatus.ACCEPTED, Role.RESTAURANT, Instant.now(), null);
		orders.saveAndFlush(order);
		job = jobs.saveAndFlush(new DispatchJob(order));
		jdbc.update("UPDATE dispatch_jobs SET status = 'OFFER_PENDING' WHERE id = ?", job.getId());
		Instant now = Instant.now();
		offer = offers.saveAndFlush(new RiderOffer(job, rider, 1, 100.0, now, now.plusSeconds(30)));
	}

	@Test
	void shouldAcceptValidOfferAndCreateAssignment() throws Exception {
		accept(riderToken, offer.getId()).andExpect(status().isOk())
				.andExpect(jsonPath("$.offer_id").value(offer.getId().toString()))
				.andExpect(jsonPath("$.order_id").value(order.getId().toString()))
				.andExpect(jsonPath("$.rider_id").value(rider.getId().toString()))
				.andExpect(jsonPath("$.assignment_id").isNotEmpty())
				.andExpect(jsonPath("$.status").value("ACCEPTED"))
				.andExpect(jsonPath("$.capacity").value(2))
				.andExpect(jsonPath("$.active_assignments").value(1))
				.andExpect(jsonPath("$.available_capacity").value(1));

		entityManager.flush();
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM rider_assignments WHERE order_id = ?"
				+ " AND status = 'ACTIVE'", Integer.class, order.getId()));
		assertEquals("ACCEPTED", jdbc.queryForObject("SELECT status FROM rider_offers WHERE id = ?", String.class,
				offer.getId()));
		assertEquals("ASSIGNED", jdbc.queryForObject("SELECT status FROM dispatch_jobs WHERE id = ?", String.class,
				job.getId()));
		assertEquals(1, jdbc.queryForObject("SELECT active_assignments FROM riders WHERE id = ?", Integer.class,
				rider.getId()));
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?"
				+ " AND event_type = 'RIDER_ASSIGNED'", Integer.class, order.getId()));
	}

	@Test
	void shouldReplaySuccessfulAcceptanceWithoutDuplicateAssignment() throws Exception {
		String first = accept(riderToken, offer.getId()).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String second = accept(riderToken, offer.getId()).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		String firstAssignment = JsonPath.read(first, "$.assignment_id");
		String secondAssignment = JsonPath.read(second, "$.assignment_id");
		assertEquals(firstAssignment, secondAssignment);
		assertEquals(1, assignments.count());
		assertEquals(1, jdbc.queryForObject("SELECT active_assignments FROM riders WHERE id = ?", Integer.class,
				rider.getId()));
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?"
				+ " AND event_type = 'RIDER_ASSIGNED'", Integer.class, order.getId()));
	}

	@Test
	void shouldRejectNonPendingOffer() throws Exception {
		jdbc.update("UPDATE rider_offers SET status = 'EXPIRED' WHERE id = ?", offer.getId());
		entityManager.clear();

		accept(riderToken, offer.getId()).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("OFFER_NOT_PENDING"));

		assertEquals(0, assignments.count());
	}

	@Test
	void shouldRejectExpiredOffer() throws Exception {
		jdbc.update(
				"UPDATE rider_offers SET created_at = now() - interval '60 seconds', expires_at = now() - interval '1 second' WHERE id = ?",
				offer.getId());
		entityManager.clear();

		accept(riderToken, offer.getId()).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("OFFER_EXPIRED"));

		assertEquals(0, assignments.count());
	}

	@Test
	void shouldLogConflictCodeCorrelationAndTransactionTimings() throws Exception {
		String requestId = "acc045-offer-conflict-test";
		jdbc.update("UPDATE rider_offers SET created_at = now() - interval '60 seconds',"
				+ " expires_at = now() - interval '1 second' WHERE id = ?", offer.getId());
		entityManager.clear();
		Logger logger = (Logger) LoggerFactory.getLogger(com.acciora.dispatch.application.OfferAcceptanceService.class);
		ListAppender<ILoggingEvent> appender = new ListAppender<>();
		appender.start();
		logger.addAppender(appender);
		try {
			accept(riderToken, rider.getId(), offer.getId(), requestId).andExpect(status().isConflict())
					.andExpect(jsonPath("$.code").value("OFFER_EXPIRED"));
		}
		finally {
			logger.detachAppender(appender);
			appender.stop();
		}
		String message = appender.list.stream().map(ILoggingEvent::getFormattedMessage)
				.filter(line -> line.contains("OFFER_ACCEPTANCE_CONFLICT"))
				.findFirst().orElse("");
		assertTrue(message.contains("code=OFFER_EXPIRED"), message);
		assertTrue(message.contains("requestId=" + requestId), message);
		assertTrue(message.contains("offerId=" + offer.getId()), message);
		assertTrue(message.contains("elapsedBeforeConflictMs="), message);
		assertTrue(message.contains("orderLockMs="), message);
	}

	@Test
	void shouldConcealOtherRidersOffer() throws Exception {
		accept(otherRiderToken, offer.getId()).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("OFFER_NOT_FOUND"));
	}

	@Test
	void shouldReturnNotFoundForUnknownOffer() throws Exception {
		accept(riderToken, java.util.UUID.randomUUID()).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("OFFER_NOT_FOUND"));
	}

	@Test
	void shouldRejectRiderAtCapacity() throws Exception {
		rider.setActiveAssignments(2);
		riders.saveAndFlush(rider);

		accept(riderToken, offer.getId()).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RIDER_CAPACITY_EXCEEDED"));

		assertEquals(0, assignments.count());
	}

	@Test
	void shouldRejectUnavailableRider() throws Exception {
		rider.updateAvailability(false);
		riders.saveAndFlush(rider);

		accept(riderToken, offer.getId()).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RIDER_UNAVAILABLE"));
	}

	@Test
	void shouldRejectOfflineRider() throws Exception {
		locations.remove(rider.getId());

		accept(riderToken, offer.getId()).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RIDER_OFFLINE"));
	}

	@Test
	void shouldRejectAlreadyAssignedOrder() throws Exception {
		accept(riderToken, offer.getId()).andExpect(status().isOk());
		entityManager.flush();
		RiderOffer second = offers.saveAndFlush(new RiderOffer(job, otherRider, 2, 100.0,
				Instant.now(), Instant.now().plusSeconds(30)));

		accept(otherRiderToken, otherRider.getId(), second.getId()).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ORDER_ALREADY_ASSIGNED"));
	}

	@Test
	void shouldRejectCancelledOrder() throws Exception {
		order.transitionTo(OrderStatus.CANCELLED, Role.RESTAURANT, Instant.now(), "cancelled");
		orders.saveAndFlush(order);

		accept(riderToken, offer.getId()).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ORDER_NOT_ASSIGNABLE"));
	}

	@Test
	void shouldRejectNonRiderAndUnauthenticated() throws Exception {
		accept(customerToken, offer.getId()).andExpect(status().isForbidden());
		mvc.perform(post("/api/riders/{id}/offers/{offerId}/accept", rider.getId(), offer.getId()))
				.andExpect(status().isUnauthorized());
	}

	private ResultActions accept(String token, java.util.UUID offerId) throws Exception {
		return accept(token, rider.getId(), offerId);
	}

	private ResultActions accept(String token, java.util.UUID riderId, java.util.UUID offerId) throws Exception {
		return accept(token, riderId, offerId, null);
	}

	private ResultActions accept(String token, java.util.UUID riderId, java.util.UUID offerId, String requestId)
			throws Exception {
		var request = post("/api/riders/{id}/offers/{offerId}/accept", riderId, offerId)
				.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON).content("{}");
		if (requestId != null) {
			request.header("X-Request-ID", requestId);
		}
		return mvc.perform(request);
	}

	private Rider createRider(String email, String name, int capacity) {
		User user = users.save(new User(email, passwordEncoder.encode(PASSWORD), Role.RIDER, true));
		Rider created = riders.saveAndFlush(new Rider(user, name, capacity));
		created.updateAvailability(true);
		riders.saveAndFlush(created);
		locations.update(created.getId(), 21.1459, 79.0883, null, Duration.ofSeconds(60));
		return created;
	}

	private String login(String email) throws Exception {
		String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}
								""".formatted(email, PASSWORD)))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.access_token");
	}
}
