package com.acciora.infrastructure.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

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

	@Test
	void shouldQueueDispatchWorkWhenAllWorkersAreBusy() throws Exception {
		ThreadPoolTaskExecutor executor = new SchedulingConfiguration().dispatchWorkerExecutor();
		executor.initialize();
		CountDownLatch workersStarted = new CountDownLatch(4);
		CountDownLatch releaseWorkers = new CountDownLatch(1);
		try {
			for (int index = 0; index < 4; index++) {
				executor.execute(() -> {
					workersStarted.countDown();
					try {
						releaseWorkers.await(2, TimeUnit.SECONDS);
					}
					catch (InterruptedException exception) {
						Thread.currentThread().interrupt();
					}
				});
			}
			assertThat(workersStarted.await(2, TimeUnit.SECONDS)).isTrue();

			CompletableFuture<String> queued = CompletableFuture.supplyAsync(() -> "processed", executor);

			releaseWorkers.countDown();
			assertThat(queued.get(2, TimeUnit.SECONDS)).isEqualTo("processed");
		}
		finally {
			releaseWorkers.countDown();
			executor.shutdown();
		}
	}
}
