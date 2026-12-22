package com.acciora.order;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.order.domain.Order;
import com.acciora.order.domain.OrderStatus;
import com.acciora.order.domain.OrderStatusHistory;
import com.acciora.order.domain.PaymentStatus;
import com.acciora.order.persistence.OrderRepository;
import com.acciora.order.persistence.OrderStatusHistoryRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Transactional
class OrderPersistenceIT extends IntegrationTestSupport {

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private CustomerRepository customerRepository;

	@Autowired
	private RestaurantRepository restaurantRepository;

	@Autowired
	private OrderRepository orderRepository;

	@Autowired
	private OrderStatusHistoryRepository historyRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private Customer customer;

	private Restaurant restaurant;

	@BeforeEach
	void setUp() {
		User customerUser = userRepository.save(new User("buyer@example.com", "hash", Role.CUSTOMER, true));
		customer = customerRepository.save(new Customer(customerUser, "Buyer"));
		User restaurantUser = userRepository.save(new User("kitchen@example.com", "hash", Role.RESTAURANT, true));
		restaurant = restaurantRepository.save(new Restaurant(restaurantUser, "Kitchen", 21.1458, 79.0882, "Address"));
	}

	@Test
	void shouldPersistOrderWithSnapshotAndMonetaryValues() {
		Order order = orderRepository.saveAndFlush(newOrder(new BigDecimal("450.00")));

		Order stored = orderRepository.findById(order.getId()).orElseThrow();

		assertEquals(OrderStatus.PLACED, stored.getStatus());
		assertEquals(PaymentStatus.PENDING, stored.getPaymentStatus());
		assertEquals(0, new BigDecimal("450.00").compareTo(stored.getTotal()));
		assertEquals("INR", stored.getCurrency());
		assertEquals(21.1458, stored.getPickupLatitude(), 0.000001);
		assertEquals(79.0882, stored.getPickupLongitude(), 0.000001);
		assertEquals(customer.getId(), stored.getCustomer().getId());
		assertEquals(restaurant.getId(), stored.getRestaurant().getId());
		assertNotNull(stored.getCreatedAt());
		assertNotNull(stored.getUpdatedAt());
		assertEquals(0, stored.getVersion());
	}

	@Test
	void shouldRejectNegativeOrOverPreciseTotalsInDomain() {
		assertThrows(IllegalArgumentException.class, () -> newOrder(new BigDecimal("-1.00")));
		assertThrows(IllegalArgumentException.class, () -> newOrder(new BigDecimal("10.999")));
	}

	@Test
	void shouldEnforceDatabaseTotalConstraint() {
		Order order = orderRepository.saveAndFlush(newOrder(new BigDecimal("10.00")));

		assertThrows(DataIntegrityViolationException.class,
				() -> jdbcTemplate.update("UPDATE orders SET total = -5 WHERE id = ?", order.getId()));
	}

	@Test
	void shouldEnforceRequiredRelationships() {
		assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update("""
				INSERT INTO orders (id, customer_id, restaurant_id, status, payment_status, total, currency,
				                    delivery_latitude, delivery_longitude, pickup_latitude, pickup_longitude,
				                    created_at, updated_at, version)
				VALUES (gen_random_uuid(), gen_random_uuid(), gen_random_uuid(), 'PLACED', 'PENDING', 10.00, 'INR',
				        0, 0, 0, 0, now(), now(), 0)
				"""));
	}

	@Test
	void shouldAuditOrderLifecycleHistory() {
		Order order = orderRepository.saveAndFlush(newOrder(new BigDecimal("100.00")));
		historyRepository.saveAndFlush(
				new OrderStatusHistory(order, null, OrderStatus.PLACED, null, "Order created"));
		historyRepository.saveAndFlush(
				new OrderStatusHistory(order, OrderStatus.PLACED, OrderStatus.ACCEPTED, null, "Restaurant accepted"));

		var history = historyRepository.findAllByOrderIdOrderByOccurredAtAsc(order.getId());

		assertEquals(2, history.size());
		assertEquals(OrderStatus.PLACED, history.get(0).getNewStatus());
		assertNull(history.get(0).getPreviousStatus());
		assertEquals(OrderStatus.ACCEPTED, history.get(1).getNewStatus());
		assertEquals(OrderStatus.PLACED, history.get(1).getPreviousStatus());
		assertNotNull(history.get(0).getOccurredAt());
	}

	private Order newOrder(BigDecimal total) {
		return new Order(customer, restaurant, total, "INR", 21.1502, 79.0921, "Customer Address");
	}

}
