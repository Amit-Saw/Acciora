package com.acciora.payment.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class PaymentSignatureVerifierTest {

	private static final long NOW = 1797935400L;
	// Published evaluator test fixture, not an application default or production credential.
	private static final String SECRET = "whsec_aiopen_r2_test";
	private static final byte[] BODY = """
			{"id":"payment-event-001","type":"payment.succeeded","data":{"order_id":"order-uuid","amount":450.00}}\
			""".getBytes(StandardCharsets.UTF_8);
	private static final String NODE_SIGNATURE = "cced571740ad49adc8c33163e81829fcc172d9ce47ce1f5f829c335a9ab91c7f";

	private final PaymentSignatureVerifier verifier = new PaymentSignatureVerifier(
			new PaymentWebhookProperties(SECRET, 300), Clock.fixed(Instant.ofEpochSecond(NOW), ZoneOffset.UTC));

	@Test
	void shouldAcceptIndependentNodeCryptoReferenceVector() {
		assertDoesNotThrow(() -> verifier.verify("t=" + NOW + ",v1=" + NODE_SIGNATURE, BODY));
	}

	@ParameterizedTest
	@ValueSource(longs = {-300, -299, 0, 299, 300})
	void shouldAcceptTimestampsWithinInclusiveTolerance(long difference) throws Exception {
		long timestamp = NOW + difference;
		assertDoesNotThrow(() -> verifier.verify(sign(Long.toString(timestamp), BODY, SECRET), BODY));
	}

	@ParameterizedTest
	@ValueSource(longs = {-301, 301, Long.MAX_VALUE})
	void shouldRejectTimestampsOutsideTolerance(long difference) throws Exception {
		String timestamp = Long.toString(difference == Long.MAX_VALUE ? difference : NOW + difference);
		var exception = assertThrows(WebhookSignatureException.class,
				() -> verifier.verify(sign(timestamp, BODY, SECRET), BODY));
		assertEquals("WEBHOOK_TIMESTAMP_EXPIRED", exception.getCode());
	}

	static Stream<String> malformedHeaders() {
		String signature = NODE_SIGNATURE;
		return Stream.of(null, "", " ", "v1=" + signature, "t=" + NOW, "t=,v1=" + signature,
				"t=abc,v1=" + signature, "t=-1,v1=" + signature, "t=+1797935400,v1=" + signature,
				"t=9223372036854775808,v1=" + signature, "t=" + NOW + ",v1=gg" + signature.substring(2),
				"t=" + NOW + ",v1=aa", "t=" + NOW + ",v1=" + signature + "aa",
				"t=" + NOW + ",t=" + NOW + ",v1=" + signature,
				"t=" + NOW + ",v1=" + signature + ",v1=" + signature,
				"t=" + NOW + ",v1=" + signature + ",", "t=" + NOW + ",v2=" + signature,
				"t=" + NOW + ",v1=" + signature + "\r\n", "x".repeat(1024));
	}

	@ParameterizedTest
	@MethodSource("malformedHeaders")
	void shouldRejectMissingMalformedOrAmbiguousHeaders(String header) {
		var exception = assertThrows(WebhookSignatureException.class, () -> verifier.verify(header, BODY));
		assertEquals("INVALID_WEBHOOK_SIGNATURE", exception.getCode());
		assertFalse(exception.getMessage().contains(SECRET));
	}

	@Test
	void shouldRejectWrongSecret() throws Exception {
		var exception = assertThrows(WebhookSignatureException.class,
				() -> verifier.verify(sign(Long.toString(NOW), BODY, "a-different-test-key"), BODY));
		assertEquals("INVALID_WEBHOOK_SIGNATURE", exception.getCode());
	}

	@Test
	void shouldRejectWhitespaceOrAmountChangesToSignedBody() {
		for (String changed : new String[] {new String(BODY, StandardCharsets.UTF_8) + "\n",
				new String(BODY, StandardCharsets.UTF_8).replace("450.00", "451.00")}) {
			assertThrows(WebhookSignatureException.class,
					() -> verifier.verify("t=" + NOW + ",v1=" + NODE_SIGNATURE,
							changed.getBytes(StandardCharsets.UTF_8)));
		}
	}

	@Test
	void shouldVerifyUtf8BytesWithoutReserializingJson() throws Exception {
		byte[] body = "{ \"name\": \"नागपुर\", \"amount\": 450.00 }\n".getBytes(StandardCharsets.UTF_8);
		String header = sign(Long.toString(NOW), body, SECRET);
		assertDoesNotThrow(() -> verifier.verify(header, body));
	}

	@Test
	void shouldUseExactTimestampTextIncludingLeadingZeros() throws Exception {
		String header = sign("0" + NOW, BODY, SECRET);
		assertDoesNotThrow(() -> verifier.verify(header, BODY));
	}

	@Test
	void shouldAcceptReorderedFieldsAndUppercaseHex() {
		assertDoesNotThrow(() -> verifier.verify("v1=" + NODE_SIGNATURE.toUpperCase(java.util.Locale.ROOT)
				+ ",t=" + NOW, BODY));
	}

	@Test
	void shouldRejectMissingBody() {
		assertThrows(WebhookSignatureException.class,
				() -> verifier.verify("t=" + NOW + ",v1=" + NODE_SIGNATURE, null));
	}

	@Test
	void shouldRequireExactTimestampWhenToleranceIsZero() throws Exception {
		var strict = new PaymentSignatureVerifier(new PaymentWebhookProperties(SECRET, 0),
				Clock.fixed(Instant.ofEpochSecond(NOW), ZoneOffset.UTC));
		assertDoesNotThrow(() -> strict.verify(sign(Long.toString(NOW), BODY, SECRET), BODY));
		assertThrows(WebhookSignatureException.class,
				() -> strict.verify(sign(Long.toString(NOW - 1), BODY, SECRET), BODY));
	}

	@Test
	void shouldRedactSecretInConfigurationToString() {
		assertFalse(new PaymentWebhookProperties(SECRET, 300).toString().contains(SECRET));
	}

	private String sign(String timestamp, byte[] body, String secret) throws Exception {
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
		mac.update((timestamp + ".").getBytes(StandardCharsets.US_ASCII));
		return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(mac.doFinal(body));
	}
}
