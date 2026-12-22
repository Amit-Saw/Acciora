package com.acciora.support.application;

import com.acciora.support.tools.SupportToolAdapter;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SupportConfiguration {

	/**
	 * Resolved lazily: {@code @ConditionalOnBean} in a user configuration can be
	 * evaluated before Spring AI's auto-configuration registers the model. A
	 * NullBean (returned when no model is configured) is absent to callers, so
	 * SupportService keeps using its explicit deterministic fallback.
	 */
	@Bean
	AiSupportGateway springAiSupportGateway(ObjectProvider<ChatModel> chatModels, SupportToolAdapter tools) {
		ChatModel chatModel = chatModels.getIfAvailable();
		if (chatModel == null) {
			return null;
		}
		return new SpringAiSupportGateway(ChatClient.builder(chatModel).build(), tools);
	}
}
