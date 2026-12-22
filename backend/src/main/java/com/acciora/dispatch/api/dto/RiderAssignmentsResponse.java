package com.acciora.dispatch.api.dto;

import java.util.List;

public record RiderAssignmentsResponse(
		List<RiderAssignmentSummary> assignments,
		int page,
		int size,
		long totalElements,
		int totalPages) {
}
