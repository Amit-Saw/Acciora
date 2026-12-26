package com.acciora.infrastructure.observability;

/**
 * Container resource limits and CPU throttling counters read from cgroup v2.
 * Null fields indicate that the metric is unavailable or unlimited on the current runtime.
 */
public record CgroupInfo(
		Double cpuLimitCores,
		Long cpuThrottledPeriods,
		Long cpuThrottledUsec,
		Long memoryLimitBytes,
		Long memoryCurrentBytes) {

	public static CgroupInfo unavailable() {
		return new CgroupInfo(null, null, null, null, null);
	}
}
