package com.acciora.infrastructure.observability;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CgroupInfoReaderTest {

	@TempDir
	Path tempDir;

	@Test
	void shouldParseCgroupV2CpuAndMemoryLimits() throws Exception {
		Files.writeString(tempDir.resolve("cpu.max"), "10000 100000\n");
		Files.writeString(tempDir.resolve("cpu.stat"), """
				usage_usec 123456
				nr_periods 50
				nr_throttled 12
				throttled_usec 987654
				""");
		Files.writeString(tempDir.resolve("memory.max"), "536870912\n");
		Files.writeString(tempDir.resolve("memory.current"), "268435456\n");

		CgroupInfo info = CgroupInfoReader.readFrom(tempDir);

		assertEquals(0.1, info.cpuLimitCores(), 0.0001);
		assertEquals(12L, info.cpuThrottledPeriods());
		assertEquals(987654L, info.cpuThrottledUsec());
		assertEquals(536870912L, info.memoryLimitBytes());
		assertEquals(268435456L, info.memoryCurrentBytes());
	}

	@Test
	void shouldReturnUnavailableFieldsWhenMaxOrMissing() throws Exception {
		Files.writeString(tempDir.resolve("cpu.max"), "max 100000\n");
		Files.writeString(tempDir.resolve("memory.max"), "max\n");

		CgroupInfo info = CgroupInfoReader.readFrom(tempDir);

		assertNull(info.cpuLimitCores());
		assertNull(info.cpuThrottledPeriods());
		assertNull(info.cpuThrottledUsec());
		assertNull(info.memoryLimitBytes());
		assertNull(info.memoryCurrentBytes());
	}

	@Test
	void shouldParseCgroupV1CpuAndMemoryLimits() throws Exception {
		Path cpu = Files.createDirectories(tempDir.resolve("cpu"));
		Path memory = Files.createDirectories(tempDir.resolve("memory"));
		Files.writeString(cpu.resolve("cpu.cfs_quota_us"), "10000\n");
		Files.writeString(cpu.resolve("cpu.cfs_period_us"), "100000\n");
		Files.writeString(cpu.resolve("cpu.stat"), "nr_throttled 7\nthrottled_time 50000000\n");
		Files.writeString(memory.resolve("memory.limit_in_bytes"), "536870912\n");
		Files.writeString(memory.resolve("memory.usage_in_bytes"), "200000000\n");

		CgroupInfo info = CgroupInfoReader.readFrom(tempDir);

		assertEquals(0.1, info.cpuLimitCores(), 0.0001);
		assertEquals(7L, info.cpuThrottledPeriods());
		assertEquals(50000L, info.cpuThrottledUsec());
		assertEquals(536870912L, info.memoryLimitBytes());
		assertEquals(200000000L, info.memoryCurrentBytes());
	}

	@Test
	void shouldHandleNonExistentDirectoryGracefully() {
		CgroupInfo info = CgroupInfoReader.readFrom(tempDir.resolve("does-not-exist"));

		assertNull(info.cpuLimitCores());
		assertNull(info.cpuThrottledPeriods());
		assertNull(info.cpuThrottledUsec());
		assertNull(info.memoryLimitBytes());
		assertNull(info.memoryCurrentBytes());
	}

	@Test
	void shouldNotReportMalformedCgroupV2CountersAsMeasuredValues() throws Exception {
		Files.writeString(tempDir.resolve("cpu.max"), "invalid 0\n");
		Files.writeString(tempDir.resolve("cpu.stat"), "nr_throttled unknown\nthrottled_usec 123\n");
		Files.writeString(tempDir.resolve("memory.max"), "unreadable\n");

		CgroupInfo info = CgroupInfoReader.readFrom(tempDir);

		assertNull(info.cpuLimitCores());
		assertNull(info.cpuThrottledPeriods());
		assertEquals(123L, info.cpuThrottledUsec());
		assertNull(info.memoryLimitBytes());
	}

	@Test
	void shouldNotReportUnlimitedCgroupV1MemoryAsARealLimit() throws Exception {
		Path cpu = Files.createDirectories(tempDir.resolve("cpu"));
		Path memory = Files.createDirectories(tempDir.resolve("memory"));
		Files.writeString(cpu.resolve("cpu.cfs_quota_us"), "-1\n");
		Files.writeString(cpu.resolve("cpu.cfs_period_us"), "100000\n");
		Files.writeString(memory.resolve("memory.limit_in_bytes"), Long.MAX_VALUE + "\n");

		CgroupInfo info = CgroupInfoReader.readFrom(tempDir);

		assertNull(info.cpuLimitCores());
		assertNull(info.memoryLimitBytes());
	}
}
