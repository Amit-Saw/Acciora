package com.acciora.payment;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class PaymentWebhookConcurrencyIT extends PaymentTestSupport {

	@Test
	void shouldProcessConcurrentDuplicateEventsExactlyOnceAtBusinessLevel() throws Exception {
		List<String> responses = race(
				() -> send(payload()).andReturn().getResponse().getContentAsString(),
				() -> send(payload()).andReturn().getResponse().getContentAsString());

		assertEquals(1, count("payments"));
		assertEquals(1, count("payment_events"));
		assertEquals(1, paymentEvents());
		assertEquals(1, responses.stream().filter(response -> response.contains("\"duplicate\":false")).count());
		assertEquals(1, responses.stream().filter(response -> response.contains("\"duplicate\":true")).count());
	}

	@Test
	void shouldCreateOnePaymentForDifferentConcurrentEventsOfTheSameOrder() throws Exception {
		List<String> responses = race(
				() -> send(payload(prefix + "-a", orderId, "450.00")).andReturn().getResponse().getContentAsString(),
				() -> send(payload(prefix + "-b", orderId, "450.00")).andReturn().getResponse().getContentAsString());

		assertEquals(1, count("payments"));
		assertEquals(2, count("payment_events"));
		assertEquals(1, paymentEvents());
		assertEquals(1, responses.stream().filter(response -> response.contains("\"duplicate\":false")).count());
		assertEquals(1, responses.stream().filter(response -> response.contains("\"duplicate\":true")).count());
	}

	@Test
	void shouldKeepTerminalStateConsistentWhenCancellationRacesPayment() throws Exception {
		List<Integer> statuses = race(
				() -> send(payload()).andReturn().getResponse().getStatus(),
				() -> mvc.perform(post("/api/orders/{id}/status", orderId)
						.header("Authorization", "Bearer " + customerToken)
						.contentType(org.springframework.http.MediaType.APPLICATION_JSON)
						.content("{\"status\":\"CANCELLED\",\"reason\":\"Race with payment\"}"))
						.andReturn().getResponse().getStatus());

		assertEquals(List.of(200, 200), statuses.stream().sorted().toList());
		assertEquals("CANCELLED", state("status"));
		assertEquals("PAID", state("payment_status"));
		assertEquals(1, count("payments"));
		assertEquals(1, paymentEvents(), "Payment effects must apply exactly once");
		assertEquals(0, jdbc.queryForObject(
				"SELECT count(*) FROM dispatch_jobs WHERE order_id = ?", Integer.class, orderId),
				"A late payment must never start dispatch");
	}

	private <T> List<T> race(Callable<T> first, Callable<T> second) throws Exception {
		try (var executor = Executors.newFixedThreadPool(2)) {
			var ready = new CountDownLatch(2);
			var start = new CountDownLatch(1);
			var futures = List.of(first, second).stream().map(task -> executor.submit(() -> {
				ready.countDown();
				assertTrue(start.await(10, TimeUnit.SECONDS));
				return task.call();
			})).toList();
			try {
				assertTrue(ready.await(10, TimeUnit.SECONDS));
				start.countDown();
				return List.of(futures.getFirst().get(30, TimeUnit.SECONDS),
						futures.getLast().get(30, TimeUnit.SECONDS));
			}
			finally {
				start.countDown();
				executor.shutdownNow();
			}
		}
	}
}
