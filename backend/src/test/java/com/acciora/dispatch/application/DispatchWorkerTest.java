package com.acciora.dispatch.application;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DispatchWorkerTest {

	@Test
	void shouldApplyDocumentedBackoffSequenceWithCap() {
		assertEquals(2, DispatchWorker.backoffSeconds(1));
		assertEquals(5, DispatchWorker.backoffSeconds(2));
		assertEquals(10, DispatchWorker.backoffSeconds(3));
		assertEquals(20, DispatchWorker.backoffSeconds(4));
		assertEquals(30, DispatchWorker.backoffSeconds(5));
		assertEquals(30, DispatchWorker.backoffSeconds(50));
	}
}
