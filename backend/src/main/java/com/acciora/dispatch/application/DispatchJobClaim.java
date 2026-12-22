package com.acciora.dispatch.application;

import java.util.UUID;

public record DispatchJobClaim(UUID id, UUID orderId, int attemptCount, UUID leaseToken) {
}
