package com.acciora.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Live provider verification. Disabled unless {@code ACCIORA_GROQ_LIVE=true}
 * and the provider credentials are supplied through the environment
 * ({@code AI_API_KEY}, {@code AI_MODEL_PROVIDER=openai},
 * {@code AI_MODEL=openai/gpt-oss-20b}). Ordinary builds never call the
 * provider; deterministic substitutes cover the gateway contract.
 */
@EnabledIfEnvironmentVariable(named = "ACCIORA_GROQ_LIVE", matches = "true")
class GroqLiveSupportIT extends SupportTestSupport {

	@Test
	void shouldAnswerOrderQuestionUsingActuallyExecutedTools() throws Exception {
		ask(customerToken, """
				{"question":"What is the current status of my order, and has it been paid? Use your tools to check.","order_id":"%s"}
				""".formatted(orderId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.source").value("AI_TOOL_CALLING"))
				.andExpect(jsonPath("$.order_id").value(orderId.toString()))
				.andExpect(jsonPath("$.tools_used").value(org.hamcrest.Matchers.hasItem("getOrderDetails")))
				.andExpect(jsonPath("$.facts.order_status").value("PLACED"))
				.andExpect(jsonPath("$.facts.payment_status").value("PENDING"))
				.andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("temporarily unavailable"))));
	}

	@Test
	void shouldAnswerDelayQuestionUsingActuallyExecutedTools() throws Exception {
		ask(customerToken, """
				{"question":"Is my order delayed, and if so why? Use your tools to check.","order_id":"%s"}
				""".formatted(orderId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.source").value("AI_TOOL_CALLING"))
				.andExpect(jsonPath("$.order_id").value(orderId.toString()))
				.andExpect(jsonPath("$.tools_used.length()").value(org.hamcrest.Matchers.greaterThan(0)))
				.andExpect(jsonPath("$.delay.is_delayed").value(false))
				.andExpect(jsonPath("$.delay.primary_reason").value("NONE"));
	}
}
