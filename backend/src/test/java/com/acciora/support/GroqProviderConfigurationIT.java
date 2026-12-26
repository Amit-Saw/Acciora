package com.acciora.support;

import com.acciora.testsupport.IntegrationTestSupport;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@TestPropertySource(properties = {
		"spring.ai.model.chat=openai",
		"spring.ai.openai.api-key=test-only",
		"spring.ai.openai.chat.model=openai/gpt-oss-20b"
})
class GroqProviderConfigurationIT extends IntegrationTestSupport {

	private static final AtomicInteger REQUESTS = new AtomicInteger();

	private static final AtomicInteger TOOL_CALLS = new AtomicInteger();

	private static volatile String secondRequestBody = "";

	private static final HttpServer PROVIDER = provider();

	@Autowired private ObjectProvider<ChatModel> chatModels;

	@DynamicPropertySource
	static void providerProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.ai.openai.base-url", () -> "http://127.0.0.1:" + PROVIDER.getAddress().getPort() + "/v1");
	}

	@BeforeEach
	void resetCounters() {
		REQUESTS.set(0);
		TOOL_CALLS.set(0);
		secondRequestBody = "";
	}

	@AfterAll
	static void stopProvider() {
		PROVIDER.stop(0);
	}

	@Test
	void shouldConfigureAnOpenAiCompatibleChatModel() {
		ChatModel model = chatModels.getIfAvailable();
		assertNotNull(model, "the OpenAI-compatible provider must be available when selected");
		assertEquals("openai/gpt-oss-20b", model.getOptions().getModel());
	}

	@Test
	void shouldExecuteToolThroughOpenAiCompatibleProvider() {
		String answer = ChatClient.create(chatModels.getIfAvailable()).prompt()
				.user("Look up the test status.")
				.tools(new TestTool())
				.call()
				.content();

		assertEquals("Status is READY.", answer);
		assertEquals(1, TOOL_CALLS.get());
		assertEquals(2, REQUESTS.get());
		// Groq rejects assistant tool-call messages that replay reasoning_content.
		org.junit.jupiter.api.Assertions.assertFalse(secondRequestBody.contains("reasoning_content"),
				"reasoning content must not be replayed to Groq: " + secondRequestBody);
	}

	static class TestTool {

		@Tool(description = "Return the test status")
		public String testStatus() {
			TOOL_CALLS.incrementAndGet();
			return "READY";
		}
	}

	private static HttpServer provider() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			server.createContext("/v1/chat/completions", exchange -> {
				String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
				REQUESTS.incrementAndGet();
				if (request.contains("\"tool_call_id\"")) {
					secondRequestBody = request;
				}
				String message = request.contains("\"tool_call_id\"")
						? "\"message\":{\"role\":\"assistant\",\"content\":\"Status is READY.\"},"
								+ "\"finish_reason\":\"stop\""
						: "\"message\":{\"role\":\"assistant\",\"reasoning_content\":\"internal reasoning\","
								+ "\"tool_calls\":[{\"id\":\"call_test\","
								+ "\"type\":\"function\",\"function\":{\"name\":\"testStatus\","
								+ "\"arguments\":\"{}\"}}]},\"finish_reason\":\"tool_calls\"";
				byte[] body = ("{\"id\":\"chatcmpl-test\",\"object\":\"chat.completion\",\"created\":1,"
						+ "\"model\":\"openai/gpt-oss-20b\",\"choices\":[{\"index\":0," + message + "}]}")
						.getBytes(StandardCharsets.UTF_8);
				exchange.getResponseHeaders().add("Content-Type", "application/json");
				exchange.sendResponseHeaders(200, body.length);
				exchange.getResponseBody().write(body);
				exchange.close();
			});
			server.start();
			return server;
		}
		catch (IOException exception) {
			throw new IllegalStateException(exception);
		}
	}
}
