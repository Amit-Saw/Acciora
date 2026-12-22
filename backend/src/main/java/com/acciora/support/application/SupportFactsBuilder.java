package com.acciora.support.application;

import com.acciora.support.tools.OrderSupportTools;
import com.acciora.support.tools.SupportContext;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class SupportFactsBuilder {

	private final OrderSupportTools tools;

	public SupportFactsBuilder(OrderSupportTools tools) {
		this.tools = tools;
	}

	public SupportAnswerFacts facts(SupportContext context, UUID orderId) {
		var details = tools.getOrderDetails(context, orderId);
		var dispatch = tools.getDispatchStatus(context, orderId);
		var tracking = tools.getRiderTracking(context, orderId);
		var eta = tools.getDeliveryEstimate(context, orderId);
		var delay = tools.getDelayClassification(context, orderId);

		return new SupportAnswerFacts(
				new com.acciora.support.api.dto.SupportAnswerResponse.FactsView(details.status(),
						details.paymentStatus(), dispatch.jobStatus(), eta.minutes(), tracking.online()),
				new com.acciora.support.api.dto.SupportAnswerResponse.DelayView(delay.delayed(),
						delay.primaryReason().name(),
						delay.supportingReasons().stream().map(Enum::name).toList(), delay.evaluatedAt()));
	}
}
