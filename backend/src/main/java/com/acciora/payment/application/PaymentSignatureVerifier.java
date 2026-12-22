package com.acciora.payment.application;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.HexFormat;
import java.util.regex.Pattern;

@Component
public class PaymentSignatureVerifier {

	private static final Pattern TIMESTAMP = Pattern.compile("[0-9]{1,19}");
	private static final Pattern SIGNATURE = Pattern.compile("[0-9a-fA-F]{64}");

	private final SecretKeySpec key;
	private final long toleranceSeconds;
	private final Clock clock;

	public PaymentSignatureVerifier(PaymentWebhookProperties properties, Clock clock) {
		this.key = new SecretKeySpec(properties.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
		this.toleranceSeconds = properties.toleranceSeconds();
		this.clock = clock;
	}

	public void verify(String header, byte[] rawBody) {
		if (header == null || header.length() > 512 || header.indexOf('\r') >= 0
				|| header.indexOf('\n') >= 0 || rawBody == null) {
			throw invalid();
		}
		String[] fields = header.split(",", -1);
		if (fields.length != 2) {
			throw invalid();
		}
		String timestamp = null;
		String signature = null;
		for (String field : fields) {
			String part = field.trim();
			if (part.startsWith("t=") && timestamp == null) {
				timestamp = part.substring(2);
			}
			else if (part.startsWith("v1=") && signature == null) {
				signature = part.substring(3);
			}
			else {
				throw invalid();
			}
		}
		if (timestamp == null || signature == null || !TIMESTAMP.matcher(timestamp).matches()
				|| !SIGNATURE.matcher(signature).matches()) {
			throw invalid();
		}
		long epochSeconds;
		try {
			epochSeconds = Long.parseLong(timestamp);
		}
		catch (NumberFormatException exception) {
			throw invalid();
		}
		long difference;
		try {
			difference = Math.subtractExact(epochSeconds, clock.instant().getEpochSecond());
		}
		catch (ArithmeticException exception) {
			throw expired();
		}
		if (difference < -toleranceSeconds || difference > toleranceSeconds) {
			throw expired();
		}
		byte[] expected;
		try {
			// Mac instances are request-local: javax.crypto.Mac is not thread-safe.
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(key);
			mac.update(timestamp.getBytes(StandardCharsets.US_ASCII));
			mac.update((byte) '.');
			expected = mac.doFinal(rawBody);
		}
		catch (GeneralSecurityException exception) {
			throw new IllegalStateException("Payment signature verification is unavailable.", exception);
		}
		if (!MessageDigest.isEqual(expected, HexFormat.of().parseHex(signature))) {
			throw invalid();
		}
	}

	private WebhookSignatureException invalid() {
		return new WebhookSignatureException("INVALID_WEBHOOK_SIGNATURE", "The payment signature is invalid.");
	}

	private WebhookSignatureException expired() {
		return new WebhookSignatureException("WEBHOOK_TIMESTAMP_EXPIRED",
				"The payment signature timestamp is outside the permitted tolerance.");
	}
}
