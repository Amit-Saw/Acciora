package com.acciora.payment.application;

import com.acciora.shared.error.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PaymentSignatureHttpTest {

	private static final String SECRET = "test-only-signature-http-secret";
	private static final long NOW = 1797935400L;
	private static final byte[] BODY = "{ \"city\": \"नागपुर\", \"amount\": 450.00 }\n"
			.getBytes(StandardCharsets.UTF_8);
	private MockMvc mvc;

	@BeforeEach
	void setUp() {
		var verifier = new PaymentSignatureVerifier(new PaymentWebhookProperties(SECRET, 300),
				Clock.fixed(Instant.ofEpochSecond(NOW), ZoneOffset.UTC));
		mvc = MockMvcBuilders.standaloneSetup(new SignatureOnlyTestController(verifier))
				.setControllerAdvice(new GlobalExceptionHandler()).build();
	}

	@Test
	void shouldDeliverOriginalBodyBytesToVerifier() throws Exception {
		mvc.perform(post("/signature-test").contentType(MediaType.APPLICATION_JSON)
				.header("X-Signature", signature(NOW)).content(BODY)).andExpect(status().isNoContent());
	}

	@Test
	void shouldReturnStructured401ForModifiedBody() throws Exception {
		mvc.perform(post("/signature-test").contentType(MediaType.APPLICATION_JSON)
				.header("X-Signature", signature(NOW)).content(new String(BODY, StandardCharsets.UTF_8).trim()))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_SIGNATURE"))
				.andExpect(jsonPath("$.status").value(401));
	}

	@Test
	void shouldReturnStructured401ForStaleTimestamp() throws Exception {
		mvc.perform(post("/signature-test").contentType(MediaType.APPLICATION_JSON)
				.header("X-Signature", signature(NOW - 301)).content(BODY))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("WEBHOOK_TIMESTAMP_EXPIRED"));
	}

	@Test
	void shouldRejectDuplicateOrMissingSignatureHeaders() throws Exception {
		mvc.perform(post("/signature-test").contentType(MediaType.APPLICATION_JSON)
				.header("X-Signature", signature(NOW), signature(NOW)).content(BODY))
				.andExpect(status().isUnauthorized());
		mvc.perform(post("/signature-test").contentType(MediaType.APPLICATION_JSON).content(BODY))
				.andExpect(status().isUnauthorized());
	}

	private String signature(long timestamp) throws Exception {
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
		mac.update((timestamp + ".").getBytes(StandardCharsets.US_ASCII));
		return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(mac.doFinal(BODY));
	}

	// Test adapter only: no payment acknowledgment or business effect is simulated.
	@RestController
	static class SignatureOnlyTestController {

		private final PaymentSignatureVerifier verifier;

		SignatureOnlyTestController(PaymentSignatureVerifier verifier) {
			this.verifier = verifier;
		}

		@PostMapping("/signature-test")
		@ResponseStatus(HttpStatus.NO_CONTENT)
		void verify(@RequestHeader HttpHeaders headers, @RequestBody byte[] body) {
			List<String> signatures = headers.get("X-Signature");
			if (signatures == null || signatures.size() != 1) {
				throw new WebhookSignatureException("INVALID_WEBHOOK_SIGNATURE", "The payment signature is invalid.");
			}
			verifier.verify(signatures.getFirst(), body);
		}
	}
}
