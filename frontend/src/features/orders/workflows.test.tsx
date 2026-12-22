import { describe, expect, it, vi } from "vitest";
import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { jsonResponse, loginBody } from "../../test/helpers";
import { openWorkflow, orderFixture, pageOf, restaurantFixture } from "../../test/workflowFixtures";

function stubApi(role = "CUSTOMER", handler?: (path: string, init?: RequestInit) => Promise<Response | undefined> | Response | undefined) {
	const fetchMock = vi.fn(async (input: string | URL | Request, init?: RequestInit) => {
		const path = String(input);
		if (path === "/api/auth/login") return jsonResponse(loginBody(role));
		if (handler) {
			const response = await handler(path, init);
			if (response) return response;
		}
		if (path.startsWith("/api/restaurants/")) return jsonResponse(restaurantFixture);
		if (path.startsWith("/api/restaurants?")) return jsonResponse({
			restaurants: [restaurantFixture], page: 0, size: 20, total_elements: 1, total_pages: 1
		});
		if (path === "/api/orders/order-1") return jsonResponse(orderFixture);
		if (path.startsWith("/api/orders?")) return jsonResponse(pageOf([orderFixture]));
		throw new Error(`Unexpected request: ${path}`);
	});
	vi.stubGlobal("fetch", fetchMock);
	return fetchMock;
}

describe("customer and restaurant workflows", () => {
	it("shows backend restaurants and never offers ordering for an unavailable restaurant", async () => {
		stubApi("CUSTOMER", path => path.startsWith("/api/restaurants?") ? jsonResponse({
			restaurants: [restaurantFixture, { ...restaurantFixture, id: "closed", name: "Closed Kitchen", accepting_orders: false }],
			page: 0, size: 20, total_elements: 2, total_pages: 1
		}) : undefined);
		await openWorkflow("/customer/restaurants");
		expect(await screen.findByRole("heading", { name: "Garden Kitchen" })).toBeInTheDocument();
		const closed = screen.getByRole("heading", { name: "Closed Kitchen" }).closest("section")!;
		expect(within(closed).queryByRole("link", { name: "Create order" })).not.toBeInTheDocument();
		expect(within(closed).getByText("Not accepting orders")).toBeInTheDocument();
	});

	it("keeps the exact idempotency key and payload on a network-error retry", async () => {
		let creates = 0;
		const fetchMock = stubApi("CUSTOMER", (path, init) => {
			if (path === "/api/orders" && init?.method === "POST") {
				if (++creates === 1) throw new TypeError("Network connection lost");
				return jsonResponse(orderFixture, 201);
			}
			return undefined;
		});
		await openWorkflow("/customer/orders/new?restaurant=restaurant-1");
		await screen.findByRole("heading", { name: "Create order" });
		await userEvent.type(screen.getByLabelText("Order total (INR)"), "125.50");
		await userEvent.type(screen.getByLabelText("Delivery latitude"), "21.15");
		await userEvent.type(screen.getByLabelText("Delivery longitude"), "79.09");
		await userEvent.type(screen.getByLabelText("Delivery address (optional)"), "Library Road");
		await userEvent.click(screen.getByRole("button", { name: "Place order" }));
		expect(await screen.findByRole("button", { name: "Retry same order" })).toBeInTheDocument();
		expect(screen.getByLabelText("Order total (INR)")).toBeDisabled();
		await userEvent.click(screen.getByRole("button", { name: "Retry same order" }));
		await screen.findByRole("heading", { name: "Order details" });
		const calls = fetchMock.mock.calls.filter(([path]) => String(path) === "/api/orders");
		expect(calls).toHaveLength(2);
		expect(calls[0][1]?.body).toEqual(calls[1][1]?.body);
		const firstKey = new Headers(calls[0][1]?.headers).get("Idempotency-Key");
		expect(firstKey).toBeTruthy();
		expect(new Headers(calls[1][1]?.headers).get("Idempotency-Key")).toBe(firstKey);
		expect(JSON.parse(String(calls[0][1]?.body))).toEqual({
			restaurant_id: "restaurant-1", total: 125.5, delivery_lat: 21.15, delivery_lng: 79.09,
			delivery_address: "Library Road"
		});
	});

	it("rejects invalid order input without creating a resource", async () => {
		const fetchMock = stubApi();
		await openWorkflow("/customer/orders/new?restaurant=restaurant-1");
		await screen.findByRole("heading", { name: "Create order" });
		await userEvent.type(screen.getByLabelText("Order total (INR)"), "1.001");
		await userEvent.type(screen.getByLabelText("Delivery latitude"), "91");
		await userEvent.click(screen.getByRole("button", { name: "Place order" }));
		expect(screen.getByText("Enter a non-negative amount with at most two decimal places.")).toBeInTheDocument();
		expect(screen.getByText("Latitude must be between -90 and 90.")).toBeInTheDocument();
		expect(fetchMock.mock.calls.some(([path]) => String(path) === "/api/orders")).toBe(false);
	});

	it("filters and paginates order history on the server", async () => {
		const fetchMock = stubApi("CUSTOMER", path => path.startsWith("/api/orders?")
			? jsonResponse(pageOf([orderFixture], new URL(path, "http://test").searchParams.get("page") === "1" ? 1 : 0, 25))
			: undefined);
		await openWorkflow("/customer/orders");
		await screen.findByText("order-1");
		await userEvent.selectOptions(screen.getByLabelText("Order status"), "DELIVERED");
		await waitFor(() => expect(fetchMock.mock.calls.some(([path]) => String(path).includes("status=DELIVERED"))).toBe(true));
		await userEvent.click(await screen.findByRole("button", { name: "Next page" }));
		await waitFor(() => expect(fetchMock.mock.calls.some(([path]) =>
			String(path).includes("page=1") && String(path).includes("status=DELIVERED"))).toBe(true));
	});

	it("never offers acceptance for an unpaid restaurant order", async () => {
		stubApi("RESTAURANT");
		await openWorkflow("/restaurant/orders/order-1");
		await screen.findByRole("heading", { name: "Order details" });
		expect(screen.getByText("Awaiting verified payment")).toBeInTheDocument();
		expect(screen.queryByRole("button", { name: "Accept order" })).not.toBeInTheDocument();
	});

	it("refreshes authoritative details after a lifecycle conflict without optimistic success", async () => {
		let conflict = false;
		stubApi("RESTAURANT", (path, init) => {
			if (path.endsWith("/status") && init?.method === "POST") {
				conflict = true;
				return jsonResponse({ code: "INVALID_ORDER_TRANSITION", message: "The order changed." }, 409);
			}
			if (path === "/api/orders/order-1") return jsonResponse({
				...orderFixture, payment_status: "PAID", status: conflict ? "CANCELLED" : "PLACED"
			});
			return undefined;
		});
		await openWorkflow("/restaurant/orders/order-1");
		await userEvent.click(await screen.findByRole("button", { name: "Accept order" }));
		expect(await screen.findByRole("alert")).toHaveTextContent("The order changed");
		await waitFor(() => expect(screen.queryByRole("button", { name: "Accept order" })).not.toBeInTheDocument());
		expect(screen.getByText("Cancelled", { selector: "[data-order-status]" })).toBeInTheDocument();
	});

	it("uses a new identity only after deliberately starting a different order", async () => {
		vi.stubGlobal("confirm", vi.fn(() => true));
		const fetchMock = stubApi("CUSTOMER", (path, init) => {
			if (path === "/api/orders" && init?.method === "POST") throw new TypeError("Lost response");
			return undefined;
		});
		await openWorkflow("/customer/orders/new?restaurant=restaurant-1");
		await userEvent.type(await screen.findByLabelText("Order total (INR)"), "10");
		await userEvent.type(screen.getByLabelText("Delivery latitude"), "21");
		await userEvent.type(screen.getByLabelText("Delivery longitude"), "79");
		await userEvent.click(screen.getByRole("button", { name: "Place order" }));
		await userEvent.click(await screen.findByRole("button", { name: "Start a different order" }));
		await userEvent.clear(screen.getByLabelText("Order total (INR)"));
		await userEvent.type(screen.getByLabelText("Order total (INR)"), "20");
		await userEvent.click(screen.getByRole("button", { name: "Place order" }));
		await screen.findByRole("button", { name: "Retry same order" });
		const requests = fetchMock.mock.calls.filter(([path]) => String(path) === "/api/orders");
		expect(requests).toHaveLength(2);
		expect(new Headers(requests[0][1]?.headers).get("Idempotency-Key"))
			.not.toBe(new Headers(requests[1][1]?.headers).get("Idempotency-Key"));
		expect(JSON.parse(String(requests[1][1]?.body)).total).toBe(20);
	});

	it("rechecks restaurant availability on the create page", async () => {
		stubApi("CUSTOMER", path => path === "/api/restaurants/restaurant-1"
			? jsonResponse({ ...restaurantFixture, accepting_orders: false }) : undefined);
		await openWorkflow("/customer/orders/new?restaurant=restaurant-1");
		expect(await screen.findByRole("alert")).toHaveTextContent("not accepting orders");
		expect(screen.queryByRole("button", { name: "Place order" })).not.toBeInTheDocument();
	});

	it("cancels a customer order only after confirmation and uses the returned state", async () => {
		const confirm = vi.fn(() => false);
		vi.stubGlobal("confirm", confirm);
		const fetchMock = stubApi("CUSTOMER", path => path.endsWith("/status")
			? jsonResponse({ ...orderFixture, status: "CANCELLED", cancelled_at: "2026-12-22T10:01:00Z" })
			: undefined);
		await openWorkflow("/customer/orders/order-1");
		await userEvent.click(await screen.findByRole("button", { name: "Cancel order" }));
		expect(fetchMock.mock.calls.some(([path]) => String(path).endsWith("/status"))).toBe(false);
		confirm.mockReturnValue(true);
		await userEvent.click(screen.getByRole("button", { name: "Cancel order" }));
		await waitFor(() => expect(screen.queryByRole("button", { name: "Cancel order" })).not.toBeInTheDocument());
		expect(screen.getByText("Cancelled", { selector: "[data-order-status]" })).toBeInTheDocument();
		const request = fetchMock.mock.calls.find(([path]) => String(path).endsWith("/status"))!;
		expect(JSON.parse(String(request[1]?.body))).toEqual({ status: "CANCELLED" });
	});

	it("marks an accepted restaurant order ready without showing completion before the response", async () => {
		let resolveUpdate!: (response: Response) => void;
		stubApi("RESTAURANT", path => {
			if (path.endsWith("/status")) return new Promise(resolve => { resolveUpdate = resolve; });
			if (path === "/api/orders/order-1") return jsonResponse({
				...orderFixture, status: "ACCEPTED", payment_status: "PAID", accepted_at: "2026-12-22T10:01:00Z"
			});
			return undefined;
		});
		await openWorkflow("/restaurant/orders/order-1");
		await userEvent.click(await screen.findByRole("button", { name: "Mark ready" }));
		expect(screen.getByRole("button", { name: "Mark ready" })).toBeDisabled();
		expect(screen.getByText("Accepted", { selector: "[data-order-status]" })).toBeInTheDocument();
		resolveUpdate(jsonResponse({ ...orderFixture, status: "READY", payment_status: "PAID" }));
		await waitFor(() => expect(screen.getByText("Ready", { selector: "[data-order-status]" })).toBeInTheDocument());
		expect(screen.queryByRole("button", { name: "Cancel order" })).not.toBeInTheDocument();
	});

	it("reports order read failures and permits retry rather than fabricating details", async () => {
		let recovered = false;
		stubApi("CUSTOMER", path => {
			if (path === "/api/orders/order-1") return recovered ? jsonResponse(orderFixture)
				: jsonResponse({ code: "ORDER_NOT_FOUND", message: "Not found" }, 404);
			return undefined;
		});
		await openWorkflow("/customer/orders/order-1");
		expect(await screen.findByRole("alert")).toHaveTextContent("could not be found");
		expect(screen.queryByText("Library Road")).not.toBeInTheDocument();
		recovered = true;
		await userEvent.click(screen.getByRole("button", { name: "Try again" }));
		expect(await screen.findByText("Library Road")).toBeInTheDocument();
	});

	it("uses server search and unavailable filtering and displays an empty result", async () => {
		const fetchMock = stubApi("CUSTOMER", path => path.startsWith("/api/restaurants?")
			? jsonResponse({ restaurants: [], page: 0, size: 20, total_elements: 0, total_pages: 0 })
			: undefined);
		await openWorkflow("/customer/restaurants");
		expect(await screen.findByText("No restaurants match these filters.")).toBeInTheDocument();
		await userEvent.type(screen.getByLabelText("Restaurant name"), "Garden");
		await userEvent.click(screen.getByRole("button", { name: "Search" }));
		await userEvent.selectOptions(screen.getByLabelText("Availability"), "false");
		await waitFor(() => expect(fetchMock.mock.calls.some(([path]) =>
			String(path).includes("search=Garden") && String(path).includes("accepting_orders=false"))).toBe(true));
	});

	it("requires choosing a restaurant before order entry", async () => {
		stubApi();
		await openWorkflow("/customer/orders/new");
		expect(screen.getByRole("link", { name: "Choose a restaurant first" })).toHaveAttribute("href", "/customer/restaurants");
		expect(screen.queryByRole("button", { name: "Place order" })).not.toBeInTheDocument();
	});
});
