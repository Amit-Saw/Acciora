package com.acciora.testsupport;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.security.SecureRandom;
import java.util.Base64;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTestSupport {

	private static final String TEST_JWT_SECRET = generateSecret();
	private static final String TEST_WEBHOOK_SECRET = generateSecret();

	private static String generateSecret() {
		byte[] secret = new byte[64];
		new SecureRandom().nextBytes(secret);
		return Base64.getEncoder().encodeToString(secret);
	}

	@DynamicPropertySource
	static void registerProperties(DynamicPropertyRegistry registry) {
		registry.add("acciora.jwt.secret", () -> TEST_JWT_SECRET);
		registry.add("acciora.payment-webhook.secret", () -> TEST_WEBHOOK_SECRET);
		// Keep scheduled workers out of tests: each scenario drives its component explicitly.
		registry.add("acciora.outbox.poll-interval-ms", () -> "3600000");
		registry.add("acciora.dispatch.consume-interval-ms", () -> "3600000");
		registry.add("acciora.dispatch.recovery-interval-ms", () -> "3600000");
		registry.add("acciora.dispatch.expiration-interval-ms", () -> "3600000");
		registry.add("acciora.rider-location.cleanup-interval-ms", () -> "3600000");
		registry.add("acciora.tracking.heartbeat-interval-ms", () -> "3600000");
	}

}
