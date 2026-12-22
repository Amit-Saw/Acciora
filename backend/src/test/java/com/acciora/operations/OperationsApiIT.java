package com.acciora.operations;

import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.order.domain.Order;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
// Keep TTL-sensitive global rider metrics isolated from other test classes.
@TestPropertySource(properties = "spring.data.redis.database=1")
class OperationsApiIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private OrderRepository orders;
	@Autowired private RiderRepository riders;
	@Autowired private RiderLocationStore locations;
	@Autowired private TokenService tokens;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private jakarta.persistence.EntityManager entityManager;

	private String adminToken;
	private String customerToken;
	private UUID delayedId;
	private UUID freshId;
	private UUID riderId;
	private Instant from;
	private Instant to;

	@BeforeEach
	void fixtures() {
		User admin = user(Role.ADMIN);
		adminToken = tokens.issue(admin, admin.getId());
		User buyer = user(Role.CUSTOMER);
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		customerToken = tokens.issue(buyer, customer.getId());
		Restaurant restaurant = restaurants.save(new Restaurant(user(Role.RESTAURANT), "Kitchen", 21, 79, null));
		delayedId = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.1, 79.1, null))
				.getId();
		freshId = orders.saveAndFlush(new Order(customer, restaurant, BigDecimal.TEN, "INR", 21.1, 79.1, null))
				.getId();
		// A unique historical window isolates filtering from other integration fixtures.
		from = Instant.parse("2020-01-01T00:00:00Z");
		to = from.plusSeconds(60);
		jdbc.update("update orders set created_at = ? where id = ?", java.sql.Timestamp.from(from.plusSeconds(10)),
				delayedId);
		riderId = riders.saveAndFlush(new Rider(user(Role.RIDER), "Rider", 3)).getId();
		locations.update(riderId, 21, 79, null, Duration.ofSeconds(60));
		entityManager.clear();
	}

	@AfterEach
	void cleanupLocation() {
		locations.remove(riderId);
	}

	@Test
	void shouldExposeActualOverviewAndReflectPersistedChanges() throws Exception {
		var before = mvc.perform(get("/api/admin/overview").header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.orders.delayed", greaterThanOrEqualTo(1)))
				.andExpect(jsonPath("$.riders.online", greaterThanOrEqualTo(1)))
				.andExpect(jsonPath("$.riders.total_capacity", greaterThanOrEqualTo(3)))
				.andExpect(jsonPath("$.generated_at").isNotEmpty()).andReturn();
		var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
		long pending = mapper.readTree(before.getResponse().getContentAsString()).at("/payments/pending_orders").asLong();
		jdbc.update("update orders set payment_status = 'PAID' where id = ?", freshId);
		mvc.perform(get("/api/admin/overview").header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.payments.pending_orders").value(pending - 1));
	}

	@Test
	void shouldReuseStandardOrderSchemaAndApplyFilters() throws Exception {
		adminGet("/api/admin/orders?status=PLACED&payment_status=PENDING&from=" + from + "&to=" + to)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.total_elements").value(1))
				.andExpect(jsonPath("$.orders[0].id").value(delayedId.toString()))
				.andExpect(jsonPath("$.orders[0].total").value(10.0));
		adminGet("/api/admin/orders?status=DELIVERED&from=" + from + "&to=" + to)
				.andExpect(status().isOk()).andExpect(jsonPath("$.total_elements").value(0));
	}

	@Test
	void shouldClassifyBeforePaginationAndReturnExactFilteredTotals() throws Exception {
		adminGet("/api/admin/delays?reason=PAYMENT_PENDING&size=1&from=" + from + "&to=" + to)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.total_elements").value(1))
				.andExpect(jsonPath("$.total_pages").value(1))
				.andExpect(jsonPath("$.orders[0].order_id").value(delayedId.toString()))
				.andExpect(jsonPath("$.orders[0].status").value("PLACED"))
				.andExpect(jsonPath("$.orders[0].primary_reason").value("PAYMENT_PENDING"))
				.andExpect(jsonPath("$.orders[0].delay_minutes", greaterThanOrEqualTo(1)))
				.andExpect(jsonPath("$.orders[0].evaluated_at").isNotEmpty());
		adminGet("/api/admin/delays?reason=PAYMENT_PENDING&page=1&size=1&from=" + from + "&to=" + to)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.total_elements").value(1))
				.andExpect(jsonPath("$.orders").isEmpty());
		adminGet("/api/admin/delays?reason=PICKUP_DELAY&from=" + from + "&to=" + to)
				.andExpect(status().isOk()).andExpect(jsonPath("$.total_elements").value(0));
	}

	@Test
	void shouldRejectUnauthenticatedAndEveryNonAdminRole() throws Exception {
		for (String path : new String[] {"/api/admin/overview", "/api/admin/orders", "/api/admin/delays"}) {
			mvc.perform(get(path)).andExpect(status().isUnauthorized());
			mvc.perform(get(path).header("Authorization", "Bearer " + customerToken))
					.andExpect(status().isForbidden());
			for (Role role : new Role[] {Role.RESTAURANT, Role.RIDER}) {
				User user = user(role);
				mvc.perform(get(path).header("Authorization", "Bearer " + tokens.issue(user, user.getId())))
						.andExpect(status().isForbidden());
			}
		}
	}

	@Test
	void shouldRejectInvalidFiltersAndBounds() throws Exception {
		for (String path : new String[] {"/api/admin/orders", "/api/admin/delays"}) {
			for (String filter : new String[] {"page=-1", "size=0", "size=101", "from=invalid",
					"from=2021-01-01T00:00:00Z&to=2020-01-01T00:00:00Z"}) {
				adminGet(path + "?" + filter).andExpect(status().isBadRequest());
			}
		}
		adminGet("/api/admin/delays?reason=UNKNOWN").andExpect(status().isBadRequest());
		adminGet("/api/admin/orders?status=UNKNOWN").andExpect(status().isBadRequest());
	}

	@Test
	void shouldFindDelayedOrdersBeyondFirstCandidateBatch() throws Exception {
		Order original = orders.findById(freshId).orElseThrow();
		for (int index = 0; index < 101; index++) {
			Order order = orders.saveAndFlush(new Order(original.getCustomer(), original.getRestaurant(),
					BigDecimal.TEN, "INR", 21.1, 79.1, null));
			jdbc.update("""
					update orders set created_at = ?, status = 'ACCEPTED', payment_status = 'PAID',
					 accepted_at = ? where id = ?
					""", java.sql.Timestamp.from(from.plusSeconds(20)),
					java.sql.Timestamp.from(Instant.now()), order.getId());
		}
		entityManager.clear();
		adminGet("/api/admin/delays?size=1&from=" + from + "&to=" + to)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.total_elements").value(1))
				.andExpect(jsonPath("$.orders[0].order_id").value(delayedId.toString()));
	}

	@Test
	void shouldCalculateAllDurableMetricsFromDatabaseCounts() throws Exception {
		var response = adminGet("/api/admin/overview").andExpect(status().isOk()).andReturn();
		var root = new com.fasterxml.jackson.databind.ObjectMapper()
				.readTree(response.getResponse().getContentAsString());
		java.util.Map<String, String> queries = java.util.Map.ofEntries(
				java.util.Map.entry("/orders/total", "select count(*) from orders"),
				java.util.Map.entry("/orders/active", "select count(*) from orders where status not in ('DELIVERED','CANCELLED')"),
				java.util.Map.entry("/orders/delivered", "select count(*) from orders where status = 'DELIVERED'"),
				java.util.Map.entry("/orders/cancelled", "select count(*) from orders where status = 'CANCELLED'"),
				java.util.Map.entry("/riders/total", "select count(*) from riders"),
				java.util.Map.entry("/riders/active_assignments", "select count(*) from rider_assignments where status = 'ACTIVE'"),
				java.util.Map.entry("/riders/total_capacity", "select coalesce(sum(capacity),0) from riders"),
				java.util.Map.entry("/dispatch/pending_jobs", "select count(*) from dispatch_jobs where status in ('PENDING','WAITING_FOR_RIDER')"),
				java.util.Map.entry("/dispatch/pending_offers", "select count(*) from rider_offers where status = 'PENDING'"),
				java.util.Map.entry("/dispatch/expired_offers", "select count(*) from rider_offers where status = 'EXPIRED'"),
				java.util.Map.entry("/payments/confirmed_orders", "select count(*) from orders where payment_status = 'PAID'"),
				java.util.Map.entry("/payments/pending_orders", "select count(*) from orders where payment_status = 'PENDING'"));
		queries.forEach((pointer, query) -> org.junit.jupiter.api.Assertions.assertEquals(
				jdbc.queryForObject(query, Long.class).longValue(), root.at(pointer).asLong(), pointer));
	}

	@Test
	void shouldExcludeOfflineDisabledAndFullRidersFromAvailability() throws Exception {
		long baseline = overviewMetric("/riders/available");
		Rider rider = riders.findById(riderId).orElseThrow();
		rider.updateAvailability(true);
		riders.flush();
		org.junit.jupiter.api.Assertions.assertEquals(baseline + 1, overviewMetric("/riders/available"));
		rider.setActiveAssignments(3);
		riders.flush();
		org.junit.jupiter.api.Assertions.assertEquals(baseline, overviewMetric("/riders/available"));
		rider.setActiveAssignments(0);
		rider.getUser().disable();
		riders.flush();
		org.junit.jupiter.api.Assertions.assertEquals(baseline, overviewMetric("/riders/available"));
		rider.disable();
		riders.flush();
		org.junit.jupiter.api.Assertions.assertEquals(baseline, overviewMetric("/riders/available"));
		locations.remove(riderId);
		org.junit.jupiter.api.Assertions.assertEquals(baseline, overviewMetric("/riders/available"));
	}

	@Test
	void shouldTrackActualDispatchOffersAndAssignments() throws Exception {
		long pendingJobs = overviewMetric("/dispatch/pending_jobs");
		long pendingOffers = overviewMetric("/dispatch/pending_offers");
		long activeAssignments = overviewMetric("/riders/active_assignments");
		Order order = orders.findById(delayedId).orElseThrow();
		order.confirmPayment(from.plusSeconds(20));
		order.transitionTo(com.acciora.order.domain.OrderStatus.ACCEPTED, Role.RESTAURANT,
				from.plusSeconds(30), null);
		Rider rider = riders.findById(riderId).orElseThrow();
		var job = new com.acciora.dispatch.domain.DispatchJob(order);
		entityManager.persist(job);
		var offer = new com.acciora.dispatch.domain.RiderOffer(job, rider, 1, 0,
				Instant.now(), Instant.now().plusSeconds(60));
		entityManager.persist(offer);
		entityManager.flush();
		org.junit.jupiter.api.Assertions.assertEquals(pendingJobs + 1, overviewMetric("/dispatch/pending_jobs"));
		org.junit.jupiter.api.Assertions.assertEquals(pendingOffers + 1, overviewMetric("/dispatch/pending_offers"));
		offer.markAccepted(Instant.now());
		job.markAssigned(Instant.now());
		rider.consumeCapacity();
		entityManager.persist(new com.acciora.dispatch.domain.RiderAssignment(order, rider, offer, Instant.now()));
		entityManager.flush();
		org.junit.jupiter.api.Assertions.assertEquals(pendingJobs, overviewMetric("/dispatch/pending_jobs"));
		org.junit.jupiter.api.Assertions.assertEquals(pendingOffers, overviewMetric("/dispatch/pending_offers"));
		org.junit.jupiter.api.Assertions.assertEquals(activeAssignments + 1, overviewMetric("/riders/active_assignments"));
		adminGet("/api/admin/delays?from=" + from + "&to=" + to)
				.andExpect(status().isOk()).andExpect(jsonPath("$.orders[0].rider_id").value(riderId.toString()));
	}

	private long overviewMetric(String pointer) throws Exception {
		var response = adminGet("/api/admin/overview").andExpect(status().isOk()).andReturn();
		return new com.fasterxml.jackson.databind.ObjectMapper()
				.readTree(response.getResponse().getContentAsString()).at(pointer).asLong();
	}

	private ResultActions adminGet(String path) throws Exception {
		return mvc.perform(get(path).header("Authorization", "Bearer " + adminToken));
	}

	private User user(Role role) {
		return users.save(new User(UUID.randomUUID() + "@example.com", "unused", role, true));
	}
}
