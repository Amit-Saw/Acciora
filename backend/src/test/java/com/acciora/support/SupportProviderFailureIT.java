package com.acciora.support;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SupportProviderFailureIT.FailingModelConfiguration.class)
class SupportProviderFailureIT extends SupportTestSupport {

	@Test
	void shouldIdentifyProviderFailureAndReturnExplicitFallback() throws Exception {
		ask(customerToken, """
				{"question":"Where is my order?","order_id":"%s"}
				""".formatted(orderId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.source").value("DETERMINISTIC_FALLBACK"))
				.andExpect(jsonPath("$.answer").value(
						org.hamcrest.Matchers.containsString("temporarily unavailable")));
	}

	@TestConfiguration
	static class FailingModelConfiguration {

		@Bean
		@Primary
		ChatModel failingChatModel() {
			ChatModel model = mock(ChatModel.class);
			when(model.getDefaultOptions()).thenReturn(ChatOptions.builder().build());
			when(model.call(any(Prompt.class))).thenThrow(new RuntimeException("provider is down"));
			return model;
		}
	}
}
