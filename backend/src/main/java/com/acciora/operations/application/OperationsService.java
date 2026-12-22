package com.acciora.operations.application;

import com.acciora.dispatch.domain.AssignmentStatus;
import com.acciora.dispatch.persistence.RiderAssignmentRepository;
import com.acciora.operations.api.dto.DelayedOrderPageResponse;
import com.acciora.operations.api.dto.DelayedOrderPageResponse.DelayedOrder;
import com.acciora.operations.api.dto.OverviewResponse;
import com.acciora.operations.persistence.OperationsRepository;
import com.acciora.rider.location.RiderLocationProperties;
import com.acciora.rider.location.RiderLocationStore;
import com.acciora.support.delay.DelayClassificationService;
import com.acciora.support.delay.DelayDurationCalculator;
import com.acciora.support.delay.DelayEvidenceCollector;
import com.acciora.support.delay.DelayReason;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class OperationsService {

	private static final int BATCH_SIZE = 100;

	private final OperationsRepository repository;
	private final RiderLocationStore locations;
	private final RiderLocationProperties locationProperties;
	private final DelayClassificationService classification;
	private final DelayEvidenceCollector evidence;
	private final DelayDurationCalculator duration;
	private final RiderAssignmentRepository assignments;
	private final Clock clock;

	public OperationsService(OperationsRepository repository, RiderLocationStore locations,
			RiderLocationProperties locationProperties, DelayClassificationService classification,
			DelayEvidenceCollector evidence, DelayDurationCalculator duration,
			RiderAssignmentRepository assignments, Clock clock) {
		this.repository = repository;
		this.locations = locations;
		this.locationProperties = locationProperties;
		this.classification = classification;
		this.evidence = evidence;
		this.duration = duration;
		this.assignments = assignments;
		this.clock = clock;
	}

	public OverviewResponse overview() {
		Instant now = clock.instant();
		var counts = repository.counts();
		long online = 0;
		long available = 0;
		for (int offset = 0; ; offset += BATCH_SIZE) {
			var batch = repository.riders(offset, BATCH_SIZE);
			for (var rider : batch) {
				boolean fresh = locations.find(rider.id()).map(location ->
						Duration.between(location.updatedAt(), now).getSeconds()
								< locationProperties.offlineThresholdSeconds()).orElse(false);
				if (fresh) {
					online++;
					if (rider.available() && rider.enabled() && rider.userEnabled()
							&& rider.activeAssignments() < rider.capacity()) {
						available++;
					}
				}
			}
			if (batch.size() < BATCH_SIZE) {
				break;
			}
		}
		long delayed = delays(null, 0, 1, null, null).totalElements();
		return new OverviewResponse(new OverviewResponse.Orders(counts.totalOrders(), counts.activeOrders(),
				counts.deliveredOrders(), counts.cancelledOrders(), delayed),
				new OverviewResponse.Riders(counts.totalRiders(), online, available,
						counts.activeAssignments(), counts.totalCapacity()),
				new OverviewResponse.Dispatch(counts.pendingJobs(), counts.pendingOffers(), counts.expiredOffers()),
				new OverviewResponse.Payments(counts.confirmedOrders(), counts.pendingOrders()), now);
	}

	public DelayedOrderPageResponse delays(DelayReason reason, int page, int size, Instant from, Instant to) {
		List<DelayedOrder> result = new ArrayList<>();
		long total = 0;
		long start = (long) page * size;
		// Classify and filter the entire candidate set BEFORE paginating. Limiting
		// candidates to the requested page would hide delays and produce false totals.
		for (int offset = 0; ; offset += BATCH_SIZE) {
			var batch = repository.activeOrders(offset, BATCH_SIZE, from, to);
			for (var order : batch) {
				var delay = classification.classifyOrder(order.id());
				if (!delay.delayed() || (reason != null && delay.primaryReason() != reason)) {
					continue;
				}
				if (total >= start && result.size() < size) {
					var assignment = assignments.findByOrderIdAndStatus(order.id(), AssignmentStatus.ACTIVE);
					result.add(new DelayedOrder(order.id(), order.status().name(), delay.primaryReason(),
							duration.minutes(evidence.collect(order.id()), delay.primaryReason()),
							assignment.map(active -> active.getRider().getId()).orElse(null),
							delay.evaluatedAt(), delay.supportingReasons()));
				}
				total++;
			}
			if (batch.size() < BATCH_SIZE) {
				break;
			}
		}
		int pages = (int) Math.ceil((double) total / size);
		return new DelayedOrderPageResponse(List.copyOf(result), page, size, total, pages);
	}
}
