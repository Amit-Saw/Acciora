package com.acciora.support;

import com.acciora.support.application.AiSupportGateway;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import java.util.List;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SupportUngroundedModelIT.UngroundedModelConfiguration.class)
class SupportUngroundedModelIT extends SupportTestSupport {

	@Test
	void shouldClassifyGeneralModelResponseWithoutClaimingToolCalls() throws Exception {
		ask(customerToken, "{\"question\":\"Hello\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.source").value("AI_GENERAL"))
				.andExpect(jsonPath("$.tools_used.length()").value(0));
	}

	@Test
	void shouldNotReturnUngroundedOrderSpecificModelResponse() throws Exception {
		ask(customerToken, """
				{"question":"Where is my order?","order_id":"%s"}
				""".formatted(orderId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.source").value("DETERMINISTIC_FALLBACK"))
				.andExpect(jsonPath("$.facts.order_status").value("PLACED"))
				.andExpect(jsonPath("$.tools_used.length()").value(0));
	}

	@Test
	void shouldReportExecutedToolsForGroundedResponse() throws Exception {
		ask(customerToken, """
				{"question":"Use order tool","order_id":"%s"}
				""".formatted(orderId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.source").value("AI_TOOL_CALLING"))
				.andExpect(jsonPath("$.tools_used[0]").value("getOrderDetails"));
	}

	@TestConfiguration
	static class UngroundedModelConfiguration {

		@Bean
		@Primary
		AiSupportGateway ungroundedModel() {
			return (context, orderId, question) -> new AiSupportGateway.AiAnswer("Model answer",
					question.equals("Use order tool") ? List.of("getOrderDetails") : List.of());
		}
	}
}
