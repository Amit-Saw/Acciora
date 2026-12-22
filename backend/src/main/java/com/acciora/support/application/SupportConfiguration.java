package com.acciora.support.application;

import com.acciora.support.tools.SupportToolAdapter;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SupportConfiguration {

	@Bean
	@ConditionalOnBean(ChatModel.class)
	AiSupportGateway springAiSupportGateway(ChatModel chatModel, SupportToolAdapter tools) {
		return new SpringAiSupportGateway(ChatClient.builder(chatModel).build(), tools);
	}
}
