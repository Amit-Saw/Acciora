package com.acciora;

import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.restaurant.domain.Restaurant;
import com.acciora.restaurant.persistence.RestaurantRepository;
import com.acciora.rider.domain.Rider;
import com.acciora.rider.persistence.RiderRepository;
import com.acciora.testsupport.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class ActorPersistenceIT {

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private CustomerRepository customerRepository;

	@Autowired
	private RestaurantRepository restaurantRepository;

	@Autowired
	private RiderRepository riderRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void shouldPersistCustomerRestaurantAndRiderActors() {
		User customerUser = userRepository.save(new User("Customer@Example.com", "hash", Role.CUSTOMER, true));
		Customer customer = customerRepository.save(new Customer(customerUser, "Demo Customer"));

		User restaurantUser = userRepository.save(new User("restaurant@example.com", "hash", Role.RESTAURANT, true));
		Restaurant restaurant = restaurantRepository
				.save(new Restaurant(restaurantUser, "Demo Kitchen", 21.1458, 79.0882, "Demo Address"));

		User riderUser = userRepository.save(new User("rider@example.com", "hash", Role.RIDER, true));
		Rider rider = riderRepository.save(new Rider(riderUser, "Demo Rider", 2));

		assertNotNull(customer.getId());
		assertNotNull(restaurant.getId());
		assertNotNull(rider.getId());
		assertEquals("customer@example.com", customerUser.getEmail());
		assertEquals(0, rider.getActiveAssignments());
		assertEquals(2, rider.getCapacity());
		assertNotNull(customerUser.getCreatedAt());
		assertNotNull(customerUser.getUpdatedAt());
		assertNotNull(customer.getCreatedAt());
		assertNotNull(restaurant.getCreatedAt());
		assertNotNull(restaurant.getUpdatedAt());
		assertNotNull(rider.getCreatedAt());
	}

	@Test
	void shouldTrackRiderVersionAndUpdatedAtOnMutation() {
		User user = userRepository.save(new User("rider-update@example.com", "hash", Role.RIDER, true));
		Rider rider = riderRepository.saveAndFlush(new Rider(user, "Demo Rider", 2));
		long initialVersion = rider.getVersion();

		rider.setActiveAssignments(1);
		Rider updated = riderRepository.saveAndFlush(rider);

		assertEquals(1, updated.getActiveAssignments());
		assertTrue(updated.getVersion() > initialVersion);
		assertNotNull(updated.getUpdatedAt());
	}

	@Test
	void shouldRejectDuplicateUserEmail() {
		userRepository.saveAndFlush(new User("duplicate@example.com", "hash", Role.CUSTOMER, true));

		assertThrows(DataIntegrityViolationException.class,
				() -> userRepository.saveAndFlush(new User("Duplicate@Example.com", "hash", Role.RIDER, true)));
	}

	@Test
	void shouldRejectSecondProfileForSameUser() {
		User user = userRepository.save(new User("shared@example.com", "hash", Role.CUSTOMER, true));
		customerRepository.saveAndFlush(new Customer(user, "First Profile"));

		assertThrows(DataIntegrityViolationException.class,
				() -> customerRepository.saveAndFlush(new Customer(user, "Second Profile")));
	}

	@Test
	void shouldRejectProfileForUnknownUser() {
		assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
				"INSERT INTO customers (id, user_id, display_name, created_at) "
						+ "VALUES (gen_random_uuid(), gen_random_uuid(), 'Orphan', now())"));
	}

	@Test
	void shouldEnforceRiderCapacityAtDatabaseLevel() {
		User user = userRepository.save(new User("rider-db@example.com", "hash", Role.RIDER, true));
		Rider rider = riderRepository.saveAndFlush(new Rider(user, "Demo Rider", 2));

		assertThrows(DataIntegrityViolationException.class,
				() -> jdbcTemplate.update("UPDATE riders SET active_assignments = capacity + 1 WHERE id = ?",
						rider.getId()));
	}

	@Test
	void shouldRejectActiveAssignmentsBeyondCapacityInDomain() {
		User user = userRepository.save(new User("rider-domain@example.com", "hash", Role.RIDER, true));
		Rider rider = new Rider(user, "Demo Rider", 2);

		assertThrows(IllegalArgumentException.class, () -> rider.setActiveAssignments(3));
	}

}
