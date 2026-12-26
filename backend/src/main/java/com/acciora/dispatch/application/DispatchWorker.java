package com.acciora.dispatch.application;

import com.acciora.dispatch.messaging.DispatchMessage;
import com.acciora.dispatch.messaging.DispatchMessageHandler;
import com.acciora.infrastructure.observability.PerformanceMetrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Durable dispatch worker. It claims a job with a lease, performs the dispatch
 * step, and releases the claim using its lease token so a stale worker can
 * never overwrite a newer worker's result.
 */
@Component
public class DispatchWorker implements DispatchMessageHandler {

	private static final Logger log = LoggerFactory.getLogger(DispatchWorker.class);

	private static final long LEASE_SECONDS = 30;

	private final DispatchJobStore store;

	private final DispatchAssignmentService assignmentService;

	private final Clock clock;

	private final PerformanceMetrics metrics;

	public DispatchWorker(DispatchJobStore store, DispatchAssignmentService assignmentService, Clock clock,
			PerformanceMetrics metrics) {
		this.store = store;
		this.assignmentService = assignmentService;
		this.clock = clock;
		this.metrics = metrics;
	}

	@Override
	public void handle(DispatchMessage message) {
		Instant now = clock.instant();
		if ("ORDER_ACCEPTED".equals(message.eventType())) {
			store.ensureJob(message.aggregateId(), now);
		}
		else if (!"DISPATCH_REQUESTED".equals(message.eventType())) {
			return;
		}
		UUID leaseToken = UUID.randomUUID();
		Optional<DispatchJobClaim> claim = store.claim(message.aggregateId(), leaseToken, now,
				now.plusSeconds(LEASE_SECONDS));
		if (claim.isEmpty()) {
			return; // another worker owns an unexpired lease
		}
		DispatchJobClaim job = claim.get();
		long startedNanos = System.nanoTime();
		try {
			boolean offered = assignmentService.createOffer(job.orderId(), job.id(), leaseToken);
			if (!offered) {
				store.releaseForRetry(job.id(), leaseToken,
						clock.instant().plusSeconds(backoffSeconds(job.attemptCount())), "NO_ELIGIBLE_RIDER",
						clock.instant());
			}
		}
		catch (RuntimeException exception) {
			store.releaseForRetry(job.id(), leaseToken, clock.instant().plusSeconds(30), "PROCESSING_ERROR",
					clock.instant());
			log.warn("Dispatch job {} failed; message remains pending", job.id());
			throw exception;
		}
		finally {
			metrics.recordWorkerDuration(Duration.ofNanos(System.nanoTime() - startedNanos));
		}
	}

	static int backoffSeconds(int attemptCount) {
		return switch (Math.min(attemptCount, 5)) {
			case 1 -> 2;
			case 2 -> 5;
			case 3 -> 10;
			case 4 -> 20;
			default -> 30;
		};
	}
}
