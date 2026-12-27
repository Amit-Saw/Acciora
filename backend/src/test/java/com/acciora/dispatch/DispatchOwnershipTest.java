package com.acciora.dispatch;

import com.acciora.dispatch.application.DispatchJobStore;
import com.acciora.dispatch.application.DispatchRecoveryScheduler;
import com.acciora.dispatch.application.OfferExpirationScheduler;
import com.acciora.dispatch.application.OfferExpirationService;
import com.acciora.dispatch.messaging.DispatchMessageHandler;
import com.acciora.dispatch.messaging.DispatchStreamConsumer;
import com.acciora.infrastructure.messaging.OutboxEventStore;
import com.acciora.infrastructure.messaging.OutboxPublisher;
import com.acciora.infrastructure.messaging.OutboxProperties;
import com.acciora.infrastructure.observability.PerformanceMetrics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class DispatchOwnershipTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withBean(StringRedisTemplate.class, () -> mock(StringRedisTemplate.class))
			.withBean(OutboxProperties.class, () -> new OutboxProperties("stream", "channel", 100, 30, 60))
			.withBean(ObjectProvider.class, () -> mock(ObjectProvider.class))
			.withBean(ThreadPoolTaskExecutor.class, ThreadPoolTaskExecutor::new)
			.withBean(DispatchJobStore.class, () -> mock(DispatchJobStore.class))
			.withBean(Clock.class, Clock::systemUTC)
			.withBean(PerformanceMetrics.class, () -> mock(PerformanceMetrics.class))
			.withBean(OfferExpirationService.class, () -> mock(OfferExpirationService.class))
			.withBean(OutboxEventStore.class, () -> mock(OutboxEventStore.class))
			.withUserConfiguration(DispatchStreamConsumer.class, DispatchRecoveryScheduler.class,
					OfferExpirationScheduler.class, OutboxPublisher.class);

	@Test
	void backgroundDispatchBeansRunByDefault() {
		runner.run(context -> {
			assertThat(context).hasSingleBean(DispatchStreamConsumer.class);
			assertThat(context).hasSingleBean(DispatchRecoveryScheduler.class);
			assertThat(context).hasSingleBean(OfferExpirationScheduler.class);
			assertThat(context).hasSingleBean(OutboxPublisher.class);
		});
	}

	@Test
	void backgroundDispatchBeansAreAbsentWhenOwnershipIsDisabled() {
		runner.withPropertyValues("acciora.dispatch.enabled=false").run(context -> {
			assertThat(context).doesNotHaveBean(DispatchStreamConsumer.class);
			assertThat(context).doesNotHaveBean(DispatchRecoveryScheduler.class);
			assertThat(context).doesNotHaveBean(OfferExpirationScheduler.class);
			assertThat(context).doesNotHaveBean(OutboxPublisher.class);
		});
	}
}
