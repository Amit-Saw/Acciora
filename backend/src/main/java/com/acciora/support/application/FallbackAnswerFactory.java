package com.acciora.support.application;

import com.acciora.support.api.dto.SupportAnswerResponse;
import com.acciora.support.tools.SupportContext;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Explicit, clearly identified deterministic answer used when the model is
 * unavailable or disabled. It never claims to be AI-generated.
 */
@Component
public class FallbackAnswerFactory {

	private final SupportFactsBuilder factsBuilder;

	public FallbackAnswerFactory(SupportFactsBuilder factsBuilder) {
		this.factsBuilder = factsBuilder;
	}

	public Fallback answer(SupportContext context, UUID orderId) {
		if (orderId == null) {
			return new Fallback("Please provide an order identifier so I can check your order.",
					"CLARIFICATION_REQUIRED");
		}
		SupportAnswerFacts facts = factsBuilder.facts(context, orderId);
		SupportAnswerResponse.FactsView view = facts.facts();
		String eta = (view.etaMinutes() == null) ? "not available yet" : view.etaMinutes() + " minutes";
		String answer = ("AI support is temporarily unavailable. Order %s is %s with payment %s; dispatch is %s "
				+ "and the rider is %s. Estimated delivery: %s. Delay classification: %s.")
				.formatted(orderId, view.orderStatus(), view.paymentStatus(),
						view.dispatchStatus() == null ? "not started" : view.dispatchStatus(),
						Boolean.TRUE.equals(view.riderOnline()) ? "online" : "offline", eta,
						facts.delay().primaryReason());

		return new Fallback(answer, "DETERMINISTIC_FALLBACK");
	}

	public record Fallback(String answer, String source) {
	}
}
