package com.acciora;

import com.acciora.testsupport.TestcontainersConfiguration;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AccioraApplicationIT {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private Flyway flyway;

	@Test
	void contextLoadsAgainstRealInfrastructure() {
		Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);

		assertEquals(1, result);
	}

	@Test
	void flywayIsConfiguredForApplicationMigrations() {
		assertNotNull(flyway);
		assertEquals("classpath:db/migration", flyway.getConfiguration().getLocations()[0].getDescriptor());
	}

}
