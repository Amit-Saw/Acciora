package com.acciora.payment.application;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PaymentWebhookPropertiesTest {

	@Test
	void shouldRequireNonblankSecretAndNonnegativeTolerance() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			var validator = factory.getValidator();
			assertFalse(validator.validate(new PaymentWebhookProperties("", 300)).isEmpty());
			assertFalse(validator.validate(new PaymentWebhookProperties(" ", 300)).isEmpty());
			assertFalse(validator.validate(new PaymentWebhookProperties("test-fixture", -1)).isEmpty());
			assertTrue(validator.validate(new PaymentWebhookProperties("test-fixture", 0)).isEmpty());
		}
	}
}
