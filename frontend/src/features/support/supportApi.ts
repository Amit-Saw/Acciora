import { apiRequest, jsonBody } from "../../shared/api/client";

export interface SupportAnswer {
	answer: string;
	order_id: string | null;
	source: string;
	facts: {
		order_status: string | null;
		payment_status: string | null;
		dispatch_status: string | null;
		eta_minutes: number | null;
		rider_online: boolean | null;
	} | null;
	delay: {
		is_delayed: boolean;
		primary_reason: string;
		secondary_reasons: string[];
		evaluated_at: string;
	} | null;
	tools_used: string[];
	generated_at: string;
}

export function askSupport(question: string, orderId?: string): Promise<SupportAnswer> {
	return apiRequest<SupportAnswer>("/api/support/ask", jsonBody({
		question,
		...(orderId ? { order_id: orderId } : {})
	}));
}
