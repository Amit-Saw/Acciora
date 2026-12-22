package com.acciora.support.delay;

import java.time.Instant;
import java.util.List;

public record DelayResult(boolean delayed, DelayReason primaryReason, List<DelayReason> supportingReasons,
		Instant evaluatedAt) {
}
