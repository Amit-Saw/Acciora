package com.acciora.auth.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class UserTest {

	@Test
	void shouldNormalizeEmailOnConstruction() {
		User user = new User("  Demo@Example.COM ", "hash", Role.CUSTOMER, true);

		assertEquals("demo@example.com", user.getEmail());
	}

	@Test
	void shouldReturnNullWhenNormalizingNullEmail() {
		assertNull(User.normalizeEmail(null));
	}

	@Test
	void shouldExposeRoleEnabledAndPasswordHash() {
		User user = new User("admin@example.com", "hash", Role.ADMIN, false);

		assertEquals(Role.ADMIN, user.getRole());
		assertFalse(user.isEnabled());
		assertEquals("hash", user.getPasswordHash());
	}

}
