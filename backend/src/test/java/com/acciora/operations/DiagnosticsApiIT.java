package com.acciora.operations;

import com.acciora.auth.application.TokenService;
import com.acciora.auth.domain.Role;
import com.acciora.auth.domain.User;
import com.acciora.auth.persistence.UserRepository;
import com.acciora.customer.domain.Customer;
import com.acciora.customer.persistence.CustomerRepository;
import com.acciora.testsupport.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Transactional
class DiagnosticsApiIT extends IntegrationTestSupport {

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private CustomerRepository customers;
	@Autowired private TokenService tokens;

	private String adminToken;
	private String customerToken;

	@BeforeEach
	void setUp() {
		User admin = users.save(new User("diag-admin@example.com", "unused", Role.ADMIN, true));
		adminToken = tokens.issue(admin, admin.getId());

		User buyer = users.save(new User("diag-customer@example.com", "unused", Role.CUSTOMER, true));
		Customer customer = customers.save(new Customer(buyer, "Buyer"));
		customerToken = tokens.issue(buyer, customer.getId());
	}

	@Test
	void shouldProtectActuatorMetricsByAdminRole() throws Exception {
		mvc.perform(get("/actuator/metrics"))
				.andExpect(status().isUnauthorized());

		mvc.perform(get("/actuator/metrics").header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isForbidden());

		mvc.perform(get("/actuator/metrics").header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.names").isArray());
	}

	@Test
	void shouldReturnProtectedRuntimeDiagnosticsForAdmin() throws Exception {
		mvc.perform(get("/api/admin/diagnostics"))
				.andExpect(status().isUnauthorized());

		mvc.perform(get("/api/admin/diagnostics").header("Authorization", "Bearer " + customerToken))
				.andExpect(status().isForbidden());

		mvc.perform(get("/api/admin/diagnostics").header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.jvm.available_processors").isNumber())
				.andExpect(jsonPath("$.jvm.heap_used_bytes").isNumber())
				.andExpect(jsonPath("$.jvm.heap_max_bytes").isNumber())
				.andExpect(jsonPath("$.jvm.thread_count").isNumber())
				.andExpect(jsonPath("$.hikari").exists())
				.andExpect(jsonPath("$.dependencies.database_round_trip_ms").isNumber())
				.andExpect(jsonPath("$.dependencies.redis_round_trip_ms").isNumber())
				.andExpect(jsonPath("$.dispatch").exists())
				.andExpect(jsonPath("$.timers").exists());
	}
}
