package com.acciora.payment;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PaymentWebhookIT extends PaymentTestSupport {

	@Test
	void shouldConfirmSignedPaymentWithoutAutomaticallyAcceptingOrder() throws Exception {
		send(payload()).andExpect(status().isOk())
				.andExpect(jsonPath("$.event_id").value(prefix))
				.andExpect(jsonPath("$.order_id").value(orderId.toString()))
				.andExpect(jsonPath("$.status").value("PROCESSED"))
				.andExpect(jsonPath("$.payment_status").value("PAID"))
				.andExpect(jsonPath("$.duplicate").value(false));
		assertEquals("PAID", state("payment_status"));
		assertEquals("PLACED", state("status"));
		assertEquals(1, count("payments"));
		assertEquals(1, count("payment_events"));
		assertEquals(1, paymentEvents());
		mvc.perform(post("/api/orders/{id}/status", orderId)
				.header("Authorization", "Bearer " + restaurantToken).contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\":\"ACCEPTED\"}")).andExpect(status().isOk());
	}

	@Test
	void shouldReplayEquivalentBusinessContentDespiteJsonFormattingAndDecimalScale() throws Exception {
		send(payload()).andExpect(status().isOk());
		String equivalent = """
				{ "data": { "amount": 450.000, "order_id": "%s" },
				  "type": "payment.succeeded", "id": "%s" }
				""".formatted(orderId, prefix);
		send(equivalent).andExpect(status().isOk()).andExpect(jsonPath("$.duplicate").value(true));
		assertEquals(1, count("payments"));
		assertEquals(1, count("payment_events"));
		assertEquals(1, paymentEvents());
	}

	@Test
	void shouldRejectConflictingEventIdentityAcrossAmountOrOrder() throws Exception {
		send(payload()).andExpect(status().isOk());
		send(payload(prefix, orderId, "451.00")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("PAYMENT_EVENT_CONFLICT"));
		send(payload(prefix, otherOrderId, "450.00")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("PAYMENT_EVENT_CONFLICT"));
		String ignoredThenSupported = "{\"id\":\"" + prefix + "-reused\",\"type\":\"payment.failed\"}";
		send(ignoredThenSupported).andExpect(status().isOk());
		send("{\"id\":\"" + prefix + "-reused\",\"type\":\"payment.succeeded\",\"data\":{\"order_id\":\""
				+ orderId + "\",\"amount\":450.00}}").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("PAYMENT_EVENT_CONFLICT"));
		assertEquals(1, count("payments"));
		assertEquals("PENDING", jdbc.queryForObject("SELECT payment_status FROM orders WHERE id = ?",
				String.class, otherOrderId));
	}

	@Test
	void shouldKeepSecondSuccessfulEventObservableWithoutDuplicateEffects() throws Exception {
		send(payload()).andExpect(status().isOk());
		send(payload(prefix + "-second", orderId, "450.00")).andExpect(status().isOk())
				.andExpect(jsonPath("$.duplicate").value(true));
		assertEquals(1, count("payments"));
		assertEquals(2, count("payment_events"));
		assertEquals(1, paymentEvents());
	}

	@Test
	void shouldRejectAmountMismatchAndAllowCorrectedRetry() throws Exception {
		for (String amount : new String[] {"449.00", "451.00"}) {
			send(payload(prefix, orderId, amount)).andExpect(status().isConflict())
					.andExpect(jsonPath("$.code").value("PAYMENT_AMOUNT_MISMATCH"));
		}
		assertEquals("PENDING", state("payment_status"));
		assertEquals(0, count("payments"));
		assertEquals(0, count("payment_events"));
		send(payload()).andExpect(status().isOk());
	}

	@Test
	void shouldRejectInvalidAmountsAndUnknownOrders() throws Exception {
		for (String amount : new String[] {"-1", "450.001", "null"}) {
			send(payload(prefix, orderId, amount)).andExpect(status().isBadRequest());
		}
		send(payload(prefix, orderId, "10000000000.00")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("PAYMENT_AMOUNT_MISMATCH"));
		send(payload(prefix, UUID.randomUUID(), "450.00")).andExpect(status().isNotFound());
		assertEquals("PENDING", state("payment_status"));
	}

	@Test
	void shouldIgnoreUnsupportedEventWithoutConfirmingPayment() throws Exception {
		String unsupported = "{\"id\":\"" + prefix + "\",\"type\":\"payment.failed\"}";
		send(unsupported).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IGNORED"));
		send(unsupported).andExpect(status().isOk()).andExpect(jsonPath("$.duplicate").value(true));
		assertEquals("PENDING", state("payment_status"));
		assertEquals(0, count("payments"));
	}

	@Test
	void shouldRecordApprovedLatePaymentWithoutReopeningCancelledOrder() throws Exception {
		mvc.perform(post("/api/orders/{id}/status", orderId)
				.header("Authorization", "Bearer " + customerToken).contentType(MediaType.APPLICATION_JSON)
				.content("{\"status\":\"CANCELLED\"}")).andExpect(status().isOk());
		send(payload()).andExpect(status().isOk()).andExpect(jsonPath("$.payment_status").value("PAID"));
		assertEquals("CANCELLED", state("status"));
		assertEquals(1, count("payments"));
		assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM outbox_events WHERE aggregate_id = ?"
				+ " AND event_type = 'ORDER_ACCEPTED'", Integer.class, orderId));
	}

	@Test
	void shouldAuthenticateBeforeParsingAndRejectDuplicateHeaders() throws Exception {
		mvc.perform(post("/api/payments/webhook").contentType(MediaType.APPLICATION_JSON).content("{bad"))
				.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_SIGNATURE"));
		String signature = sign(payload(), clock.instant().getEpochSecond());
		mvc.perform(post("/api/payments/webhook").contentType(MediaType.APPLICATION_JSON)
				.header("X-Signature", signature, signature).content(payload())).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/payments/webhook").contentType(MediaType.APPLICATION_JSON)
				.header("X-Signature", signature).content(payload() + " ")).andExpect(status().isUnauthorized());
	}

	@Test
	void shouldRejectMalformedOrAmbiguousSignedJsonAndMissingFields() throws Exception {
		for (String body : new String[] {"{bad", payload() + "{}", "null",
				"{\"id\":\"" + prefix + "\",\"id\":\"other\",\"type\":\"payment.succeeded\"}",
				"{\"type\":\"payment.succeeded\"}", "{\"id\":\"" + prefix + "\",\"type\":\"payment.succeeded\"}"}) {
			send(body).andExpect(status().isBadRequest());
		}
		assertEquals(0, count("payments"));
	}

	@Test
	void shouldRejectSignedEmptyBody() throws Exception {
		send("").andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_SIGNATURE"));
		assertEquals(0, count("payments"));
	}

	@Test
	void shouldRejectCurrencyMismatch() throws Exception {
		String usd = payload().replace("\"amount\":450.00", "\"amount\":450.00,\"currency\":\"USD\"");
		send(usd).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAYMENT_AMOUNT_MISMATCH"));
		assertEquals("PENDING", state("payment_status"));
	}

	@Test
	void shouldAcceptExplicitMatchingCurrency() throws Exception {
		String inr = payload().replace("\"amount\":450.00", "\"amount\":450.00,\"currency\":\"inr\"");
		send(inr).andExpect(status().isOk()).andExpect(jsonPath("$.payment_status").value("PAID"));
		assertEquals("PAID", state("payment_status"));
	}

	@Test
	void shouldRejectSignedEventsMissingRequiredPaymentFields() throws Exception {
		for (String body : new String[] {
				"{\"id\":\"" + prefix + "-no-data\",\"type\":\"payment.succeeded\"}",
				"{\"id\":\"" + prefix + "-no-order\",\"type\":\"payment.succeeded\",\"data\":{\"amount\":450.00}}",
				"{\"id\":\"" + prefix + "-no-amount\",\"type\":\"payment.succeeded\",\"data\":{\"order_id\":\""
						+ orderId + "\"}}"}) {
			send(body).andExpect(status().isBadRequest());
		}
		assertEquals(0, count("payments"));
	}
}
