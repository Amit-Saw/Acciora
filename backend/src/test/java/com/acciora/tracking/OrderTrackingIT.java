package com.acciora.tracking;

import com.acciora.auth.application.TokenService;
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
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class OrderTrackingIT extends IntegrationTestSupport {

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
	@Autowired private TokenService tokens;
	@Autowired private TrackingSubscriptionRegistry registry;
	@Autowired private TrackingEventDispatcher dispatcher;
	@Autowired private TrackingHeartbeatScheduler heartbeat;

	private Order order;
	private Rider rider;
	private String customerToken;
	private String otherCustomerToken;
	private String riderToken;
	private String strangerRiderToken;
	private String restaurantToken;
	private String adminToken;

	@BeforeEach
	void setUp() {
		User buyer = users.save(new User("tracking-customer@example.com", "unused", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		User otherBuyer = users.save(new User("tracking-other@example.com", "unused", Role.CUSTOMER, true));
		Customer otherCustomer = customers.save(new Customer(otherBuyer, "Other"));
		User owner = users.save(new User("tracking-restaurant@example.com", "unused", Role.RESTAURANT, true));
		Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1458, 79.0882, null));
		User riderUser = users.save(new User("tracking-rider@example.com", "unused", Role.RIDER, true));
		rider = riders.saveAndFlush(new Rider(riderUser, "Rider", 2));
		User strangerUser = users.save(new User("tracking-stranger@example.com", "unused", Role.RIDER, true));
		Rider stranger = riders.saveAndFlush(new Rider(strangerUser, "Stranger", 2));
		User admin = users.save(new User("tracking-admin@example.com", "unused", Role.ADMIN, true));

		order = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.2, 79.2, null));
		assign(order, rider);
		locations.update(rider.getId(), 21.1460, 79.0890, null, Duration.ofSeconds(60));

		customerToken = tokens.issue(buyer, customer.getId());
		otherCustomerToken = tokens.issue(otherBuyer, otherCustomer.getId());
		riderToken = tokens.issue(riderUser, rider.getId());
		strangerRiderToken = tokens.issue(strangerUser, stranger.getId());
		restaurantToken = tokens.issue(owner, restaurant.getId());
		adminToken = tokens.issue(admin, admin.getId());
	}

	@AfterEach
	void tearDown() {
		registry.allEmitters().forEach(SseEmitter::complete);
	}

	@Test
	void shouldRejectUnauthorizedSubscriptions() throws Exception {
		mvc.perform(get("/api/orders/{id}/track", order.getId())).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/orders/{id}/track", order.getId())
						.header("Authorization", "Bearer " + otherCustomerToken)
						.accept(MediaType.TEXT_EVENT_STREAM))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
		mvc.perform(get("/api/orders/{id}/track", order.getId())
						.header("Authorization", "Bearer " + strangerRiderToken)
						.accept(MediaType.TEXT_EVENT_STREAM))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
	}

	@Test
	void shouldSendInitialSnapshotToAuthorizedActors() throws Exception {
		for (String token : List.of(customerToken, riderToken, restaurantToken, adminToken)) {
			MvcResult result = subscribe(token);
			String content = result.getResponse().getContentAsString();
			assertTrue(content.contains("event:snapshot"), content);
			assertTrue(content.contains(order.getId().toString()), content);
			assertTrue(content.contains("\"rider_id\":\"" + rider.getId() + "\""), content);
			assertTrue(content.contains("\"online\":true"), content);
			assertTrue(content.contains("\"eta_availability\":\"AVAILABLE\""), content);
			assertTrue(content.contains("\"eta_minutes\":"), content);
			assertTrue(content.contains("\"sequence\":"), content);
		}
		assertEquals(4, registry.subscriberCount(order.getId()));
	}

	@Test
	void shouldDeliverLiveUpdatesAndStopAtTerminalState() throws Exception {
		MvcResult result = subscribe(customerToken);
		dispatcher.dispatch(event("ORDER_ACCEPTED", "ORDER", order.getId()));
		assertTrue(result.getResponse().getContentAsString().contains("event:order_update"));

		order.transitionTo(OrderStatus.CANCELLED, Role.CUSTOMER, Instant.now(), "Customer request");
		orders.saveAndFlush(order);
		dispatcher.dispatch(event("ORDER_CANCELLED", "ORDER", order.getId()));

		String content = result.getResponse().getContentAsString();
		assertTrue(content.contains("\"status\":\"CANCELLED\""), content);
		assertEquals(0, registry.subscriberCount(order.getId()));
	}

	@Test
	void shouldMapRiderLocationEventsToAssignedOrderSubscribers() throws Exception {
		MvcResult result = subscribe(customerToken);

		dispatcher.dispatch(event("RIDER_LOCATION", "RIDER", rider.getId()));

		assertTrue(result.getResponse().getContentAsString().contains("event:order_update"));
		assertEquals(1, registry.subscriberCount(order.getId()));
	}

	@Test
	void shouldSendHeartbeats() throws Exception {
		MvcResult result = subscribe(customerToken);

		heartbeat.heartbeat();

		assertTrue(result.getResponse().getContentAsString().contains("event:heartbeat"));
	}

	@Test
	void shouldCleanUpCompletedSubscriptions() throws Exception {
		MvcResult result = subscribe(customerToken);

		registry.emitters(order.getId()).iterator().next().complete();
		mvc.perform(asyncDispatch(result)).andExpect(status().isOk());

		assertEquals(0, registry.subscriberCount(order.getId()));
	}

	@Test
	void shouldAllowReconnectionWithFreshSnapshot() throws Exception {
		subscribe(customerToken);
		MvcResult reconnected = subscribe(customerToken);

		assertEquals(2, registry.subscriberCount(order.getId()));
		assertTrue(reconnected.getResponse().getContentAsString().contains("event:snapshot"));
	}

	@Test
	void shouldReportMissingRiderLocationAsOffline() throws Exception {
		locations.remove(rider.getId());

		MvcResult result = subscribe(customerToken);

		String content = result.getResponse().getContentAsString();
		assertTrue(content.contains("\"rider_location\":null"), content);
		assertTrue(content.contains("\"eta_availability\":\"UNAVAILABLE\""), content);
	}

	@Test
	void shouldIgnoreMalformedTrackingNotifications() throws Exception {
		MvcResult result = subscribe(customerToken);

		dispatcher.dispatch("not-json");
		dispatcher.dispatch("{\"aggregate_type\":\"ORDER\",\"aggregate_id\":\"not-a-uuid\"}");
		dispatcher.dispatch("{\"aggregate_type\":\"UNKNOWN\",\"aggregate_id\":\"" + order.getId() + "\"}");

		assertEquals(1, registry.subscriberCount(order.getId()));
		assertTrue(!result.getResponse().getContentAsString().contains("event:order_update"));
	}

	@Test
	void shouldSnapshotTerminalOrderOnConnect() throws Exception {
		order.transitionTo(OrderStatus.CANCELLED, Role.CUSTOMER, Instant.now(), "Already cancelled");
		orders.saveAndFlush(order);

		MvcResult result = mvc.perform(get("/api/orders/{id}/track", order.getId())
						.header("Authorization", "Bearer " + customerToken)
						.accept(MediaType.TEXT_EVENT_STREAM))
				.andReturn();

		assertTrue(result.getResponse().getContentAsString().contains("\"status\":\"CANCELLED\""));
	}

	@Test
	void shouldNotifySubscribersWhenAssignedRiderGoesOffline() throws Exception {
		MvcResult result = subscribe(customerToken);
		locations.remove(rider.getId());

		dispatcher.dispatch("""
				{"event_id":"%s","event_type":"RIDER_OFFLINE","aggregate_type":"RIDER","aggregate_id":"%s","occurred_at":"%s","payload":{}}
				""".formatted(UUID.randomUUID(), rider.getId(), Instant.now()));

		String content = result.getResponse().getContentAsString();
		assertTrue(content.contains("event:rider_offline"), content);
		assertTrue(content.contains(order.getId().toString()), content);
	}

	private MvcResult subscribe(String token) throws Exception {
		return mvc.perform(get("/api/orders/{id}/track", order.getId())
						.header("Authorization", "Bearer " + token)
						.accept(MediaType.TEXT_EVENT_STREAM))
				.andExpect(request().asyncStarted())
				.andReturn();
	}

	private String event(String type, String aggregateType, UUID aggregateId) {
		return """
				{"event_id":"%s","event_type":"%s","aggregate_type":"%s","aggregate_id":"%s","occurred_at":"%s","payload":{}}
				""".formatted(UUID.randomUUID(), type, aggregateType, aggregateId, Instant.now());
	}

	private void assign(Order targetOrder, Rider assignedRider) {
		DispatchJob job = jobs.saveAndFlush(new DispatchJob(targetOrder));
		Instant now = Instant.now();
		RiderOffer offer = offers.saveAndFlush(new RiderOffer(job, assignedRider, 1, 100.0, now,
				now.plusSeconds(30)));
		assignments.saveAndFlush(new RiderAssignment(targetOrder, assignedRider, offer, now));
		assignedRider.consumeCapacity();
		riders.saveAndFlush(assignedRider);
	}
}
