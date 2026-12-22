import { describe, expect, it, vi } from "vitest";
import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { jsonResponse, loginBody } from "../../test/helpers";
import { openWorkflow, orderFixture, pageOf } from "../../test/workflowFixtures";

const overview = {
	orders: { total: 300, active: 180, delivered: 110, cancelled: 10, delayed: 15 },
	riders: { total: 100, online: 92, available: 30, active_assignments: 140, total_capacity: 200 },
	dispatch: { pending_jobs: 40, pending_offers: 20, expired_offers: 12 },
	payments: { confirmed_orders: 280, pending_orders: 20 },
	generated_at: "2026-12-22T10:45:00Z"
};

function stubAdmin(handler?: (path: string) => Response | undefined) {
	const fetchMock = vi.fn(async (input: string | URL | Request) => {
		const path = String(input);
		if (path === "/api/auth/login") return jsonResponse(loginBody("ADMIN"));
		const custom = handler?.(path);
		if (custom) return custom;
		if (path === "/api/admin/overview") return jsonResponse(overview);
		if (path.startsWith("/api/admin/orders")) return jsonResponse(pageOf([orderFixture]));
		if (path.startsWith("/api/admin/delays")) return jsonResponse({ orders: [{
			order_id: "order-1", status: "READY", primary_reason: "PICKUP_DELAY", delay_minutes: 8,
			rider_id: "rider-1", evaluated_at: "2026-12-22T10:45:00Z", supporting_reasons: ["RIDER_OFFLINE"]
		}], page: 0, size: 20, total_elements: 1, total_pages: 1 });
		throw new Error(`Unexpected request: ${path}`);
	});
	vi.stubGlobal("fetch", fetchMock);
	return fetchMock;
}

describe("administrative dashboard", () => {
	it("renders actual operational metrics from the backend", async () => {
		stubAdmin();
		await openWorkflow("/admin");
		const delayed = (await screen.findByText("Delayed")).closest("section")!;
		expect(within(delayed).getByText("15")).toBeInTheDocument();
		const riders = within(screen.getByRole("region", { name: "Riders" }));
		expect(riders.getByText("92")).toBeInTheDocument();
		const dispatch = within(screen.getByRole("region", { name: "Dispatch" }));
		expect(dispatch.getByText("20")).toBeInTheDocument();
		expect(screen.getByText(/Generated/)).toBeInTheDocument();
	});

	it("filters operational orders on the server", async () => {
		const fetchMock = stubAdmin();
		await openWorkflow("/admin/orders");
		await screen.findByText("order-1");
		await userEvent.selectOptions(screen.getByLabelText("Order status"), "DELIVERED");
		await waitFor(() => expect(fetchMock.mock.calls.some(([path]) =>
			String(path).includes("/api/admin/orders?") && String(path).includes("status=DELIVERED"))).toBe(true));
		await userEvent.selectOptions(screen.getByLabelText("Payment status"), "PAID");
		await waitFor(() => expect(fetchMock.mock.calls.some(([path]) =>
			String(path).includes("status=DELIVERED") && String(path).includes("payment_status=PAID"))).toBe(true));
	});

	it("shows delay classification details and filters by primary reason", async () => {
		const fetchMock = stubAdmin();
		await openWorkflow("/admin/delays");
		expect(await screen.findByText("PICKUP_DELAY")).toBeInTheDocument();
		expect(screen.getByText("8 min")).toBeInTheDocument();
		expect(screen.getByText("rider-1")).toBeInTheDocument();
		await userEvent.selectOptions(screen.getByLabelText("Primary reason"), "OFFER_TIMEOUT");
		await waitFor(() => expect(fetchMock.mock.calls.some(([path]) =>
			String(path).includes("/api/admin/delays?") && String(path).includes("reason=OFFER_TIMEOUT"))).toBe(true));
	});

	it("protects administrative routes from non-admin roles", async () => {
		vi.stubGlobal("fetch", vi.fn(async (input: string | URL | Request) =>
			String(input) === "/api/auth/login" ? jsonResponse(loginBody("CUSTOMER")) : jsonResponse({})));
		await openWorkflow("/admin/orders");
		expect(await screen.findByRole("heading", { name: "Insufficient permission" })).toBeInTheDocument();
		expect(screen.queryByRole("heading", { name: "Operational orders" })).not.toBeInTheDocument();
	});

	it("reports operational query failures honestly", async () => {
		stubAdmin(path => path === "/api/admin/overview"
			? jsonResponse({ code: "ACCESS_DENIED", message: "Denied" }, 403) : undefined);
		await openWorkflow("/admin");
		expect(await screen.findByRole("alert")).toHaveTextContent("permission");
		expect(screen.queryByText("Pending offers")).not.toBeInTheDocument();
	});
});
