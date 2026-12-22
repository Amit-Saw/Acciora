import { describe, expect, it, vi } from "vitest";
import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { jsonResponse, loginBody } from "../../test/helpers";
import { openWorkflow } from "../../test/workflowFixtures";

function supportAnswer(source = "AI_TOOL_CALLING") {
	return {
		answer: "Your order is READY and a rider is online.",
		order_id: "order-1",
		source,
		facts: { order_status: "READY", payment_status: "PAID", dispatch_status: "ASSIGNED",
			eta_minutes: 12, rider_online: true },
		delay: { is_delayed: true, primary_reason: "PICKUP_DELAY", secondary_reasons: ["RIDER_OFFLINE"],
			evaluated_at: "2026-12-22T10:00:00Z" },
		tools_used: ["getOrderDetails", "getDeliveryEstimate"],
		generated_at: "2026-12-22T10:00:00Z"
	};
}

function stubSupport(handler: (path: string, init?: RequestInit) => Promise<Response | undefined> | Response | undefined,
	role = "CUSTOMER") {
	const fetchMock = vi.fn(async (input: string | URL | Request, init?: RequestInit) => {
		const path = String(input);
		if (path === "/api/auth/login") return jsonResponse(loginBody(role));
		const custom = await handler(path, init);
		if (custom) return custom;
		throw new Error(`Unexpected request: ${path}`);
	});
	vi.stubGlobal("fetch", fetchMock);
	return fetchMock;
}

describe("AI support", () => {
	it("shows a grounded AI answer with facts, delay and tools", async () => {
		const fetchMock = stubSupport((path, init) => path === "/api/support/ask" && init?.method === "POST"
			? jsonResponse(supportAnswer()) : undefined);
		await openWorkflow("/customer/support");
		await userEvent.click(await screen.findByRole("button", { name: "Where is my order?" }));
		expect(await screen.findByText("AI answer · grounded in backend tools")).toBeInTheDocument();
		expect(screen.getByText("Your order is READY and a rider is online.")).toBeInTheDocument();
		expect(screen.getByText(/getOrderDetails, getDeliveryEstimate/)).toBeInTheDocument();
		expect(screen.getByText(/PICKUP_DELAY \(\+ RIDER_OFFLINE\)/)).toBeInTheDocument();
		const request = fetchMock.mock.calls.find(([path]) => String(path) === "/api/support/ask")!;
		expect(JSON.parse(String(request[1]?.body))).toEqual({ question: "Where is my order?" });
	});

	it("sends an authorized order identifier only when provided", async () => {
		const fetchMock = stubSupport((path, init) => path === "/api/support/ask" && init?.method === "POST"
			? jsonResponse(supportAnswer()) : undefined);
		await openWorkflow("/customer/support");
		await userEvent.type(await screen.findByLabelText("Order ID (optional for order questions)"), "order-1");
		await userEvent.type(screen.getByLabelText("Your question"), "Is my payment confirmed?");
		await userEvent.click(screen.getByRole("button", { name: "Send question" }));
		await screen.findByText("AI answer · grounded in backend tools");
		const request = fetchMock.mock.calls.find(([path]) => String(path) === "/api/support/ask")!;
		expect(JSON.parse(String(request[1]?.body))).toEqual({
			question: "Is my payment confirmed?", order_id: "order-1"
		});
	});

	it("clearly identifies a deterministic fallback instead of presenting it as AI", async () => {
		stubSupport((path, init) => path === "/api/support/ask" && init?.method === "POST"
			? jsonResponse(supportAnswer("DETERMINISTIC_FALLBACK")) : undefined);
		await openWorkflow("/customer/support");
		await userEvent.click(await screen.findByRole("button", { name: "Why is my order delayed?" }));
		expect(await screen.findByText("Deterministic fallback · AI unavailable")).toBeInTheDocument();
		expect(screen.queryByText("AI answer · grounded in backend tools")).not.toBeInTheDocument();
	});

	it("labels a clarification request", async () => {
		stubSupport((path, init) => path === "/api/support/ask" && init?.method === "POST"
			? jsonResponse({ ...supportAnswer("CLARIFICATION_REQUIRED"), answer: "Please provide an order identifier.",
				order_id: null, facts: null, delay: null, tools_used: [] }) : undefined);
		await openWorkflow("/customer/support");
		await userEvent.click(await screen.findByRole("button", { name: "Has a rider been assigned?" }));
		expect(await screen.findByText("Clarification needed")).toBeInTheDocument();
		expect(screen.getByText("Please provide an order identifier.")).toBeInTheDocument();
	});

	it("keeps the question after a recoverable failure and prevents duplicate submission", async () => {
		let resolveRequest!: (response: Response) => void;
		const fetchMock = stubSupport((path, init) => path === "/api/support/ask" && init?.method === "POST"
			? new Promise<Response>(resolve => { resolveRequest = resolve; }) : undefined);
		await openWorkflow("/customer/support");
		await userEvent.type(await screen.findByLabelText("Your question"), "Where is my order?");
		await userEvent.click(screen.getByRole("button", { name: "Send question" }));
		expect(screen.getByRole("button", { name: "Asking…" })).toBeDisabled();
		await userEvent.click(screen.getByRole("button", { name: "Asking…" }));
		expect(fetchMock.mock.calls.filter(([path]) => String(path) === "/api/support/ask")).toHaveLength(1);
		resolveRequest(jsonResponse({ code: "SERVICE_UNAVAILABLE", message: "Support is unavailable." }, 503));
		expect(await screen.findByRole("alert")).toHaveTextContent("temporarily unavailable");
		expect(screen.getByLabelText("Your question")).toHaveValue("Where is my order?");
	});

	it("gives administrators operational suggestions with the same authorized endpoint", async () => {
		stubSupport((path, init) => path === "/api/support/ask" && init?.method === "POST"
			? jsonResponse(supportAnswer()) : undefined, "ADMIN");
		await openWorkflow("/admin/support");
		expect(await screen.findByRole("button", { name: "Which orders are delayed?" })).toBeInTheDocument();
		expect(screen.queryByRole("button", { name: "Where is my order?" })).not.toBeInTheDocument();
		await waitFor(() => expect(screen.getByRole("heading", { name: "Operational AI support" })).toBeInTheDocument());
	});
});
