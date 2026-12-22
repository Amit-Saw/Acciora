package com.acciora.payment;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

	private List<String> race(Callable<String> first, Callable<String> second) throws Exception {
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
