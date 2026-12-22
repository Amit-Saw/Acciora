package com.acciora.support.tools;

import com.acciora.support.tools.dto.DispatchStatusView;
import com.acciora.support.tools.dto.OrderDetailsView;
import com.acciora.support.tools.dto.PaymentStatusView;
import com.acciora.support.tools.dto.RiderTrackingView;
import com.acciora.tracking.EtaEstimate;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;

/**
 * Spring AI tool adapter. The caller identity comes exclusively from the
 * ToolContext populated by {@code SpringAiSupportGateway}, never from model
 * arguments. Every invocation is recorded so the API can report only tools that
 * actually executed.
 */
@Component
public class SupportToolAdapter {

	public static final String TOOLS_USED = "toolsUsed";

	private final OrderSupportTools tools;

	public SupportToolAdapter(OrderSupportTools tools) {
		this.tools = tools;
	}

	@Tool(name = "getOrderDetails", description = "Authorized order state and lifecycle timestamps for one order")
	public OrderDetailsView getOrderDetails(ToolContext toolContext, UUID orderId) {
		record(toolContext, "getOrderDetails");
		return tools.getOrderDetails(context(toolContext), orderId);
	}

	@Tool(name = "getPaymentStatus", description = "Verified payment state and total for one order")
	public PaymentStatusView getPaymentStatus(ToolContext toolContext, UUID orderId) {
		record(toolContext, "getPaymentStatus");
		return tools.getPaymentStatus(context(toolContext), orderId);
	}

	@Tool(name = "getDispatchStatus", description = "Current dispatch job, pending offer and assignment for one order")
	public DispatchStatusView getDispatchStatus(ToolContext toolContext, UUID orderId) {
		record(toolContext, "getDispatchStatus");
		return tools.getDispatchStatus(context(toolContext), orderId);
	}

	@Tool(name = "getRiderTracking", description = "Permitted rider location and freshness for one order")
	public RiderTrackingView getRiderTracking(ToolContext toolContext, UUID orderId) {
		record(toolContext, "getRiderTracking");
		return tools.getRiderTracking(context(toolContext), orderId);
	}

	@Tool(name = "getDeliveryEstimate", description = "Current deterministic delivery estimate for one order")
	public EtaEstimate getDeliveryEstimate(ToolContext toolContext, UUID orderId) {
		record(toolContext, "getDeliveryEstimate");
		return tools.getDeliveryEstimate(context(toolContext), orderId);
	}

	@Tool(name = "getDelayClassification",
			description = "Deterministic delay reasons derived from application evidence for one order")
	public com.acciora.support.delay.DelayResult getDelayClassification(ToolContext toolContext, UUID orderId) {
		record(toolContext, "getDelayClassification");
		return tools.getDelayClassification(context(toolContext), orderId);
	}

	@Tool(name = "listDelayedOrders",
			description = "Authorized administrator query listing active orders with delay evidence")
	public java.util.List<com.acciora.support.tools.dto.DelayedOrderSummary> listDelayedOrders(
			ToolContext toolContext, int limit) {
		record(toolContext, "listDelayedOrders");
		return tools.listDelayedOrders(context(toolContext), limit);
	}

	private SupportContext context(ToolContext toolContext) {
		return (SupportContext) toolContext.getContext().get(SupportContext.class.getName());
	}

	@SuppressWarnings("unchecked")
	private void record(ToolContext toolContext, String toolName) {
		((Set<String>) toolContext.getContext().get(TOOLS_USED)).add(toolName);
	}
}
