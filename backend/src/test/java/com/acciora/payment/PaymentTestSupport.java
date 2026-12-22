package com.acciora.payment;

import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.payment.application.PaymentWebhookProperties;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.HexFormat;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@AutoConfigureMockMvc
abstract class PaymentTestSupport extends IntegrationTestSupport {

	@Autowired protected MockMvc mvc;
	@Autowired protected JdbcTemplate jdbc;
	@Autowired protected TransactionTemplate transactions;
	@Autowired protected Clock clock;
	@Autowired protected PaymentWebhookProperties properties;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private RestaurantRepository restaurants;
	@Autowired private OrderRepository orders;
	@Autowired private TokenService tokens;

	protected UUID orderId;
	protected UUID otherOrderId;
	protected String prefix;
	protected String restaurantToken;
	protected String customerToken;
	private UUID customerId;
	private UUID restaurantId;
	private UUID buyerId;
	private UUID ownerId;

	@BeforeEach
	void createPaymentFixtures() {
		prefix = "payment-test-" + UUID.randomUUID();
		transactions.executeWithoutResult(tx -> {
			User buyer = users.save(new User(prefix + "-buyer@example.com", "unused", Role.CUSTOMER, true));
			buyerId = buyer.getId();
			Customer customer = customers.save(new Customer(buyer, "Buyer"));
			customerId = customer.getId();
			User owner = users.save(new User(prefix + "-owner@example.com", "unused", Role.RESTAURANT, true));
			ownerId = owner.getId();
			Restaurant restaurant = restaurants.save(new Restaurant(owner, "Kitchen", 21.1, 79.1, null));
			restaurantId = restaurant.getId();
			orderId = orders.saveAndFlush(new Order(customer, restaurant,
					new BigDecimal("450.00"), "INR", 21.2, 79.2, null)).getId();
			otherOrderId = orders.saveAndFlush(new Order(customer, restaurant,
					new BigDecimal("450.00"), "INR", 21.3, 79.3, null)).getId();
			restaurantToken = tokens.issue(owner, restaurantId);
			customerToken = tokens.issue(buyer, customerId);
		});
	}

	@AfterEach
	void cleanPaymentFixtures() {
		// No payment tables exist during the first RED run; only remove fixtures owned by this test.
		transactions.executeWithoutResult(tx -> {
			Boolean tablesExist = jdbc.queryForObject("SELECT to_regclass('public.payments') IS NOT NULL", Boolean.class);
			if (Boolean.TRUE.equals(tablesExist)) {
				jdbc.update("DELETE FROM payments WHERE order_id IN (?, ?)", orderId, otherOrderId);
				jdbc.update("DELETE FROM payment_events WHERE external_event_id LIKE ?", prefix + "%");
			}
			jdbc.update("DELETE FROM outbox_events WHERE aggregate_id IN (?, ?)", orderId, otherOrderId);
			jdbc.update("DELETE FROM order_status_history WHERE order_id IN (?, ?)", orderId, otherOrderId);
			jdbc.update("DELETE FROM orders WHERE id IN (?, ?)", orderId, otherOrderId);
			jdbc.update("DELETE FROM restaurants WHERE id = ?", restaurantId);
			jdbc.update("DELETE FROM customers WHERE id = ?", customerId);
			jdbc.update("DELETE FROM users WHERE id IN (?, ?)", buyerId, ownerId);
		});
	}

	protected String payload(String eventId, UUID targetOrder, String amount) {
		return """
				{"id":"%s","type":"payment.succeeded","data":{"order_id":"%s","amount":%s}}
				""".formatted(eventId, targetOrder, amount);
	}

	protected String payload() {
		return payload(prefix, orderId, "450.00");
	}

	protected ResultActions send(String body) throws Exception {
		return mvc.perform(post("/api/payments/webhook").contentType(MediaType.APPLICATION_JSON)
				.header("X-Signature", sign(body, clock.instant().getEpochSecond())).content(body));
	}

	protected String sign(String body, long timestamp) throws Exception {
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(properties.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
		mac.update((timestamp + ".").getBytes(StandardCharsets.US_ASCII));
		return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
	}

	protected String state(String field) {
		return jdbc.queryForObject("SELECT " + field + " FROM orders WHERE id = ?", String.class, orderId);
	}

	protected int count(String table) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE order_id = ?", Integer.class, orderId);
	}

	protected int paymentEvents() {
		return jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?"
				+ " AND event_type = 'PAYMENT_CONFIRMED'", Integer.class, orderId);
	}
}
