package com.acciora.infrastructure.observability;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Reads readable cgroup v2 resource limits and throttling counters without requiring
 * shell access. Returns null fields when files are missing, unreadable, or set to "max".
 */
public final class CgroupInfoReader {

	private static final Path DEFAULT_CGROUP_V2_PATH = Path.of("/sys/fs/cgroup");

	private CgroupInfoReader() {
	}

	public static CgroupInfo read() {
		return readFrom(DEFAULT_CGROUP_V2_PATH);
	}

	static CgroupInfo readFrom(Path root) {
		if (!Files.isDirectory(root)) {
			return CgroupInfo.unavailable();
		}
		if (Files.isReadable(root.resolve("cpu.max")) || Files.isReadable(root.resolve("memory.max"))) {
			return readV2(root);
		}
		if (Files.isDirectory(root.resolve("cpu")) || Files.isDirectory(root.resolve("memory"))) {
			return readV1(root);
		}
		return CgroupInfo.unavailable();
	}

	private static CgroupInfo readV2(Path root) {
		Double cpuLimitCores = parseCpuMax(readTrimmed(root.resolve("cpu.max")));
		Long throttledPeriods = null;
		Long throttledUsec = null;
		String cpuStat = readTrimmed(root.resolve("cpu.stat"));
		if (cpuStat != null) {
			for (String line : cpuStat.split("\\R")) {
				String[] parts = line.trim().split("\\s+");
				if (parts.length == 2) {
					if ("nr_throttled".equals(parts[0])) {
						throttledPeriods = parseLongOrNull(parts[1]);
					}
					else if ("throttled_usec".equals(parts[0])) {
						throttledUsec = parseLongOrNull(parts[1]);
					}
				}
			}
		}
		Long memoryLimit = parseLongOrNull(readTrimmed(root.resolve("memory.max")));
		Long memoryCurrent = parseLongOrNull(readTrimmed(root.resolve("memory.current")));
		return new CgroupInfo(cpuLimitCores, throttledPeriods, throttledUsec, memoryLimit, memoryCurrent);
	}

	private static CgroupInfo readV1(Path root) {
		Long quota = parseLongOrNull(readTrimmed(root.resolve("cpu/cpu.cfs_quota_us")));
		Long period = parseLongOrNull(readTrimmed(root.resolve("cpu/cpu.cfs_period_us")));
		Double cpuLimitCores = (quota != null && quota > 0 && period != null && period > 0)
				? (double) quota / period : null;
		Long throttledPeriods = null;
		Long throttledUsec = null;
		String cpuStat = readTrimmed(root.resolve("cpu/cpu.stat"));
		if (cpuStat != null) {
			for (String line : cpuStat.split("\\R")) {
				String[] parts = line.trim().split("\\s+");
				if (parts.length == 2) {
					if ("nr_throttled".equals(parts[0])) {
						throttledPeriods = parseLongOrNull(parts[1]);
					}
					else if ("throttled_time".equals(parts[0])) {
						Long nanos = parseLongOrNull(parts[1]);
						throttledUsec = nanos == null ? null : nanos / 1000L;
					}
				}
			}
		}
		Long memoryLimit = parseLongOrNull(readTrimmed(root.resolve("memory/memory.limit_in_bytes")));
		// Linux cgroup v1 uses a huge sentinel (~9e18) when memory is unlimited.
		if (memoryLimit != null && memoryLimit > (1L << 50)) {
			memoryLimit = null;
		}
		Long memoryCurrent = parseLongOrNull(readTrimmed(root.resolve("memory/memory.usage_in_bytes")));
		return new CgroupInfo(cpuLimitCores, throttledPeriods, throttledUsec, memoryLimit, memoryCurrent);
	}

	private static Double parseCpuMax(String value) {
		if (value == null) {
			return null;
		}
		String[] parts = value.split("\\s+");
		if (parts.length != 2 || "max".equals(parts[0])) {
			return null;
		}
		Long quota = parseLongOrNull(parts[0]);
		Long period = parseLongOrNull(parts[1]);
		if (quota == null || period == null || period <= 0) {
			return null;
		}
		return (double) quota / period;
	}

	private static Long parseLongOrNull(String value) {
		if (value == null || value.isEmpty() || "max".equals(value)) {
			return null;
		}
		try {
			return Long.parseLong(value);
		}
		catch (NumberFormatException ignored) {
			return null;
		}
	}

	private static String readTrimmed(Path path) {
		if (!Files.isReadable(path)) {
			return null;
		}
		try {
			return Files.readString(path).trim();
		}
		catch (IOException ignored) {
			return null;
		}
	}
}
