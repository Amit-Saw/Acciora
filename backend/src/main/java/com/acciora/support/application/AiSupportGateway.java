package com.acciora.support.application;

import com.acciora.support.tools.SupportContext;

import java.util.List;
import java.util.UUID;

/** Model-backed support capability; implementations must remain read-only. */
public interface AiSupportGateway {

	AiAnswer answer(SupportContext context, UUID orderId, String question);

	record AiAnswer(String text, List<String> toolsUsed) {
	}
}
