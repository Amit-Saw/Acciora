import { afterEach, describe, expect, it, vi } from "vitest";
import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { jsonResponse, loginBody } from "../../test/helpers";
import { openWorkflow } from "../../test/workflowFixtures";

const profile = () => ({
	id: "actor-id", display_name: "Rider", capacity: 2, active_assignments: 1, available_capacity: 1,
	available: available, online: true, last_seen_at: "2026-12-22T10:00:00Z"
});
let available = true;

const offer = () => ({
	offer_id: "offer-1", order_id: "order-1", restaurant_id: "restaurant-1", status: "PENDING",
	distance_meters: 120, created_at: new Date().toISOString(),
	expires_at: new Date(Date.now() + 30_000).toISOString(), pickup: { lat: 21.1, lng: 79.1 }
});

const assignment = (orderStatus = "READY", id = "assignment-1") => ({
	id, order_id: `order-${id}`, status: "ACTIVE", order_status: orderStatus,
	assigned_at: "2026-12-22T10:00:00Z", ended_at: null,
	pickup: { lat: 21.1, lng: 79.1 }, delivery: { lat: 21.2, lng: 79.2 }
});

type Handler = (path: string, init?: RequestInit) => Promise<Response | undefined> | Response | undefined;

function stubApi(handler?: Handler) {
	const fetchMock = vi.fn(async (input: string | URL | Request, init?: RequestInit) => {
		const path = String(input);
		if (path === "/api/auth/login") return jsonResponse(loginBody("RIDER"));
		const custom = handler ? await handler(path, init) : undefined;
		if (custom) return custom;
		if (path.endsWith("/offers")) return jsonResponse({ offers: [offer()] });
		if (path.endsWith("/assignments?page=0&size=100") || path.includes("/assignments?page=0&size=20")) {
			return jsonResponse({ assignments: [assignment()], page: 0, size: 20, total_elements: 1, total_pages: 1 });
		}
		if (path.match(/\/api\/riders\/[^/]+$/)) return jsonResponse(profile());
		throw new Error(`Unexpected request: ${path}`);
	});
	vi.stubGlobal("fetch", fetchMock);
	return fetchMock;
}

function calls(fetchMock: ReturnType<typeof stubApi>, fragment: string) {
	return fetchMock.mock.calls.filter(([path]) => String(path).includes(fragment));
}

describe("rider workflows", () => {
	afterEach(() => {
		available = true;
		vi.useRealTimers();
	});

	it("shows backend capacity and toggles availability without optimistic state", async () => {
		available = true;
		const fetchMock = stubApi((path, init) => {
			if (path.endsWith("/availability") && init?.method === "PATCH") {
				available = JSON.parse(String(init.body)).available;
				return jsonResponse(profile());
			}
			return undefined;
		});
		await openWorkflow("/rider");
		const remaining = (await screen.findByText("Remaining capacity")).closest("section")!;
		expect(within(remaining).getByText("1")).toBeInTheDocument();
		await userEvent.click(screen.getByRole("button", { name: "Go unavailable" }));
		expect(await screen.findByRole("button", { name: "Go available" })).toBeInTheDocument();
		const patch = calls(fetchMock, "/availability")[0];
		expect(patch[1]?.method).toBe("PATCH");
		expect(JSON.parse(String(patch[1]?.body))).toEqual({ available: false });
		const nav = screen.getByRole("navigation", { name: "Main navigation" });
		expect(within(nav).getByRole("link", { name: "Offers" })).toHaveAttribute("href", "/rider/offers");
		expect(within(nav).getByRole("link", { name: "Assignments" })).toHaveAttribute("href", "/rider/assignments");
	});

	it("counts down from the server expiration and accepts an offer with backend state refresh", async () => {
		const fetchMock = stubApi((path, init) => {
			if (path.endsWith("/accept") && init?.method === "POST") {
				return jsonResponse({ offer_id: "offer-1", order_id: "order-1", rider_id: "actor-id",
					assignment_id: "assignment-1", capacity: 2, active_assignments: 2, available_capacity: 0 });
			}
			return undefined;
		});
		await openWorkflow("/rider/offers");
		expect(await screen.findByRole("timer", { name: "Offer time remaining" })).toBeInTheDocument();
		expect(screen.getByText("Accept offer")).toBeEnabled();
		await userEvent.click(screen.getByRole("button", { name: "Accept offer" }));
		expect(await screen.findByText(/Offer accepted\. Assignment assignment-1/)).toBeInTheDocument();
		await waitFor(() => expect(calls(fetchMock, "/offers").length).toBeGreaterThanOrEqual(2));
		expect(calls(fetchMock, "/accept")).toHaveLength(1);
	});

	it("shows the backend conflict reason and refreshes instead of changing capacity locally", async () => {
		let attempts = 0;
		stubApi((path, init) => {
			if (path.endsWith("/accept") && init?.method === "POST") {
				attempts++;
				return jsonResponse({ code: "OFFER_EXPIRED", message: "The offer has expired." }, 409);
			}
			return undefined;
		});
		await openWorkflow("/rider/offers");
		await userEvent.click(await screen.findByRole("button", { name: "Accept offer" }));
		expect(await screen.findByRole("alert")).toHaveTextContent("The offer has expired.");
		expect(attempts).toBe(1);
		expect(screen.queryByText(/active_assignments/)).not.toBeInTheDocument();
	});

	it("disables acceptance for an already expired offer", async () => {
		stubApi(path => path.endsWith("/offers") ? jsonResponse({ offers: [{
			...offer(), expires_at: new Date(Date.now() - 1_000).toISOString()
		}] }) : undefined);
		await openWorkflow("/rider/offers");
		expect(await screen.findByRole("button", { name: "Offer expired" })).toBeDisabled();
	});

	it("uses device coordinates when permitted and displays submission failures", async () => {
		const getCurrentPosition = vi.fn((success: PositionCallback) => success({
			coords: { latitude: 12.5, longitude: 34.5 } as GeolocationCoordinates
		} as GeolocationPosition));
		Object.defineProperty(navigator, "geolocation", { configurable: true, value: { getCurrentPosition } });
		let fail = false;
		const fetchMock = stubApi((path, init) => path.endsWith("/location") && init?.method === "POST"
			? fail ? jsonResponse({ code: "LOCATION_SERVICE_UNAVAILABLE", message: "The location service is temporarily unavailable." }, 503)
				: jsonResponse({ riderId: "actor-id", lat: 12.5, lng: 34.5, online: true, updatedAt: "now" })
			: undefined);
		await openWorkflow("/rider");
		await userEvent.click(screen.getByRole("button", { name: "Use device location" }));
		await waitFor(() => expect(calls(fetchMock, "/location")).toHaveLength(1));
		expect(JSON.parse(String(calls(fetchMock, "/location")[0][1]?.body))).toEqual({ lat: 12.5, lng: 34.5 });
		expect(screen.getByText(/Sharing actual device location/)).toBeInTheDocument();
		fail = true;
		await userEvent.click(screen.getByRole("button", { name: "Stop sharing" }));
		await userEvent.click(screen.getByRole("button", { name: "Use device location" }));
		await waitFor(() => expect(screen.getByRole("alert")).toHaveTextContent("temporarily unavailable"));
	});

	it("offers pickup only for a ready order and delivery only after pickup", async () => {
		let orderStatus = "READY";
		const fetchMock = stubApi((path, init) => {
			if (path.endsWith("/status") && init?.method === "POST") {
				const requested = JSON.parse(String(init.body)).status;
				if (requested === "DELIVERED") {
					return jsonResponse({ code: "INVALID_ORDER_TRANSITION", message: "The order changed." }, 409);
				}
				orderStatus = requested;
				return jsonResponse({ id: "order-assignment-1", status: requested });
			}
			if (path.includes("/assignments?")) {
				return jsonResponse({ assignments: [assignment(orderStatus)], page: 0, size: 100,
					total_elements: 1, total_pages: 1 });
			}
			return undefined;
		});
		await openWorkflow("/rider/assignments/assignment-1");
		const pickup = await screen.findByRole("button", { name: "Confirm pickup" });
		expect(pickup).toBeEnabled();
		expect(screen.getByRole("button", { name: "Confirm delivery" })).toBeDisabled();
		await userEvent.click(pickup);
		await waitFor(() => expect(screen.getByRole("button", { name: "Confirm delivery" })).toBeEnabled());
		await userEvent.click(screen.getByRole("button", { name: "Confirm delivery" }));
		expect(await screen.findByRole("alert")).toHaveTextContent("The order changed.");
		expect(calls(fetchMock, "/api/orders/order-assignment-1/status")).toHaveLength(2);
	});
});