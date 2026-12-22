package com.acciora.operations.api.dto;

import java.time.Instant;

public record OverviewResponse(Orders orders, Riders riders, Dispatch dispatch, Payments payments,
		Instant generatedAt) {

	public record Orders(long total, long active, long delivered, long cancelled, long delayed) {
	}

	public record Riders(long total, long online, long available, long activeAssignments, long totalCapacity) {
	}

	public record Dispatch(long pendingJobs, long pendingOffers, long expiredOffers) {
	}

	public record Payments(long confirmedOrders, long pendingOrders) {
	}
}
