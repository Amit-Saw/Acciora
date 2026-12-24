package com.acciora.infrastructure.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import static org.assertj.core.api.Assertions.assertThat;

class SchedulingConfigurationTest {

	@Test
	void shouldRunIndependentScheduledWorkOnFourThreads() {
		ThreadPoolTaskScheduler scheduler = new SchedulingConfiguration().taskScheduler();
		try {
			assertThat(scheduler.getPoolSize()).isEqualTo(4);
		}
		finally {
			scheduler.shutdown();
		}
	}
}
