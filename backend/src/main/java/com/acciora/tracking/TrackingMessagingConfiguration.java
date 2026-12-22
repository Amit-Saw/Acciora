package com.acciora.tracking;

import com.acciora.infrastructure.messaging.OutboxProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
public class TrackingMessagingConfiguration {

	@Bean
	RedisMessageListenerContainer trackingListenerContainer(RedisConnectionFactory connectionFactory,
			TrackingEventDispatcher dispatcher, OutboxProperties properties) {
		RedisMessageListenerContainer container = new RedisMessageListenerContainer();
		container.setConnectionFactory(connectionFactory);
		container.addMessageListener(dispatcher, new ChannelTopic(properties.trackingChannel()));
		return container;
	}
}
