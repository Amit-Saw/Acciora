package com.acciora.support.application;

import com.acciora.support.api.dto.SupportAnswerResponse;
import com.acciora.support.api.dto.SupportQuestionRequest;
import com.acciora.support.tools.SupportContext;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class SupportService {

	private static final Logger log = LoggerFactory.getLogger(SupportService.class);

	private final ObjectProvider<AiSupportGateway> aiGateway;

	private final FallbackAnswerFactory fallbackFactory;

	private final SupportFactsBuilder factsBuilder;

	private final SupportProperties properties;

	private final Clock clock;

	private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

	public SupportService(ObjectProvider<AiSupportGateway> aiGateway, FallbackAnswerFactory fallbackFactory,
			SupportFactsBuilder factsBuilder, SupportProperties properties, Clock clock) {
		this.aiGateway = aiGateway;
		this.fallbackFactory = fallbackFactory;
		this.factsBuilder = factsBuilder;
		this.properties = properties;
		this.clock = clock;
	}

	public SupportAnswerResponse ask(Jwt jwt, SupportQuestionRequest request) {
		String question = request.question().trim();
		if (question.length() > properties.maxQuestionLength()) {
			throw new com.acciora.shared.error.InvalidRequestException("The question is too long.", List.of(
					new com.acciora.shared.error.ErrorResponse.Detail("question",
							"Maximum length is " + properties.maxQuestionLength() + " characters.")));
		}
		SupportContext context = SupportContext.from(jwt);
		UUID orderId = request.orderId();
		AiSupportGateway gateway = aiGateway.getIfAvailable();
		if (gateway != null) {
			try {
				AiSupportGateway.AiAnswer answer = invokeBounded(gateway, context, orderId, question);
				if (!answer.toolsUsed().isEmpty()) {
					return assemble(answer.text(), orderId, "AI_TOOL_CALLING", context, answer.toolsUsed());
				}
				if (orderId == null) {
					return assemble(answer.text(), null, "AI_GENERAL", context, List.of());
				}
				log.warn("AI support returned an order-specific answer without tool evidence; using fallback");
			}
			catch (Exception exception) {
				if (exception instanceof InterruptedException) {
					Thread.currentThread().interrupt();
				}
				log.warn("AI support failed; returning the explicit deterministic fallback", exception);
			}
		}
		FallbackAnswerFactory.Fallback fallback = fallbackFactory.answer(context, orderId);
		return assemble(fallback.answer(), orderId, fallback.source(), context, List.of());
	}

	private AiSupportGateway.AiAnswer invokeBounded(AiSupportGateway gateway, SupportContext context,
			UUID orderId, String question) throws Exception {
		Future<AiSupportGateway.AiAnswer> future = executor.submit(() -> gateway.answer(context, orderId, question));
		try {
			return future.get(properties.aiTimeoutSeconds(), TimeUnit.SECONDS);
		}
		catch (TimeoutException exception) {
			future.cancel(true);
			throw exception;
		}
	}

	private SupportAnswerResponse assemble(String answer, UUID orderId, String source, SupportContext context,
			List<String> toolsUsed) {
		if (orderId == null) {
			return new SupportAnswerResponse(answer, null, source, null, null, toolsUsed, clock.instant());
		}
		SupportAnswerFacts facts = factsBuilder.facts(context, orderId);
		return new SupportAnswerResponse(answer, orderId, source, facts.facts(), facts.delay(), toolsUsed,
				clock.instant());
	}

	@PreDestroy
	void shutdown() {
		executor.shutdownNow();
	}
}
