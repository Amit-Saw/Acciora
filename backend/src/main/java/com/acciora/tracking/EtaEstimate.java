package com.acciora.tracking;

import java.time.Instant;

public record EtaEstimate(EtaAvailability availability, Integer minutes, Instant estimatedArrivalAt,
		String method, Instant calculatedAt) {

	public static final String METHOD = "HAVERSINE_ESTIMATE";

	public static EtaEstimate unavailable(Instant now) {
		return new EtaEstimate(EtaAvailability.UNAVAILABLE, null, null, METHOD, now);
	}
}
