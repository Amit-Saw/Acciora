package com.acciora.dispatch.domain;

public enum DispatchJobStatus {
	PENDING,
	PROCESSING,
	WAITING_FOR_RIDER,
	OFFER_PENDING,
	ASSIGNED,
	CANCELLED,
	COMPLETED
}
