import { describe, expect, it, vi } from "vitest";
import { screen, waitFor } from "@testing-library/react";
import { jsonResponse } from "../../test/helpers";
import { openWorkflow, orderFixture } from "../../test/workflowFixtures";

vi.mock("./TrackingMap", () => ({ TrackingMap: () => <div data-testid="tracking-map" /> }));

const encoder = new TextEncoder();

interface StreamHandle {
	response: Response;
	send: (text: string) => void;
	close: () => void;
}

function sseResponse(): StreamHandle {
	let controller!: ReadableStreamDefaultController<Uint8Array>;
	const body = new ReadableStream<Uint8Array>({ start(inner) { controller = inner; } });
	return {
		response: { ok: true, status: 200, body } as unknown as Response,
		send: text => controller.enqueue(encoder.encode(text)),
		close: () => controller.close()
	};
}

function event(name: string, data: unknown): string {
	return `event: ${name}\ndata: ${JSON.stringify(data)}\n\n`;
}

function stubTracking(track: () => Response) {
	const fetchMock = vi.fn(async (input: string | URL | Request) => {
		const path = String(input);
		if (path === "/api/auth/login") {
			return jsonResponse({ access_token: "signed-token", token_type: "Bearer", expires_in: 1800,
				user: { id: "user-id", actor_id: "customer-1", display_name: "Test User", role: "CUSTOMER" } });
		}
		if (path === "/api/orders/order-1") return jsonResponse(orderFixture);
		if (path === "/api/orders/order-1/track") return track();
		throw new Error(`Unexpected request: ${path}`);
	});
	vi.stubGlobal("fetch", fetchMock);
	return fetchMock;
}

describe("OrderTrackingPage", () => {
	it("renders actual snapshot, location, ETA and timeline state from the stream", async () => {
		const handle = sseResponse();
		stubTracking(() => handle.response);
		await openWorkflow("/customer/orders/order-1/track");
		handle.send(event("snapshot", {
			order_id: "order-1", status: "ACCEPTED", payment_status: "PAID", rider_id: "rider-1",
			rider_location: { lat: 21.2, lng: 79.2, online: true, sequence: 2, updated_at: "2026-12-22T10:00:00Z" },
			eta_minutes: 12, estimated_arrival_at: "2026-12-22T10:30:00Z", eta_availability: "AVAILABLE",
			order_version: 3, timestamp: new Date().toISOString()
		}));
		expect(await screen.findByText("12 minutes · arrives", { exact: false })).toBeInTheDocument();
		expect(screen.getByTestId("tracking-map")).toBeInTheDocument();
		expect(screen.getByRole("status", { name: "Tracking connection" })).toHaveTextContent("Live");
		expect(screen.getByText(/rider-1 · online/)).toBeInTheDocument();
		const current = screen.getAllByText("ACCEPTED").find(element => element.getAttribute("aria-current") === "step");
		expect(current).toBeDefined();
		handle.send(event("rider_location", { rider_id: "rider-1", lat: 21.3, lng: 79.3, online: true,
			location_sequence: 3, timestamp: new Date().toISOString() }));
		handle.send(event("eta_updated", { eta_minutes: 8, estimated_arrival_at: "2026-12-22T10:26:00Z",
			availability: "PROVISIONAL" }));
		expect(await screen.findByText("8 minutes · arrives", { exact: false })).toBeInTheDocument();
		expect(screen.getByText(/\(PROVISIONAL\)/)).toBeInTheDocument();
		handle.close();
	});

	it("labels stale information when no recent event arrived", async () => {
		const handle = sseResponse();
		stubTracking(() => handle.response);
		await openWorkflow("/customer/orders/order-1/track");
		handle.send(event("snapshot", {
			order_id: "order-1", status: "READY", order_version: 2,
			timestamp: new Date(Date.now() - 45_000).toISOString()
		}));
		expect(await screen.findByText("Stale")).toBeInTheDocument();
		expect(screen.getByText(/may be stale/)).toBeInTheDocument();
		handle.close();
	});

	it("labels estimates as approximate and shows stale and unavailable ETA states", async () => {
		const handle = sseResponse();
		stubTracking(() => handle.response);
		await openWorkflow("/customer/orders/order-1/track");
		handle.send(event("snapshot", {
			order_id: "order-1", status: "READY", rider_id: "rider-1",
			rider_location: { lat: 21.2, lng: 79.2, online: false, sequence: 2 },
			eta_minutes: 12, eta_availability: "STALE", order_version: 3, timestamp: new Date().toISOString()
		}));
		expect(await screen.findByText(/12 minutes.*approximate.*STALE/i)).toBeInTheDocument();
		expect(screen.getByText(/rider is offline/)).toBeInTheDocument();
		handle.send(event("eta_updated", { eta_minutes: null, estimated_arrival_at: null,
			availability: "UNAVAILABLE" }));
		expect(await screen.findByText("Unavailable")).toBeInTheDocument();
		handle.close();
	});

	it("stops tracking after a terminal order and never reconnects", async () => {
		const handle = sseResponse();
		const fetchMock = stubTracking(() => handle.response);
		await openWorkflow("/customer/orders/order-1/track");
		handle.send(event("snapshot", { order_id: "order-1", status: "PICKED_UP", order_version: 4,
			timestamp: new Date().toISOString() }));
		handle.send(event("order_status", { status: "DELIVERED", order_version: 5,
			timestamp: new Date().toISOString() }));
		expect(await screen.findByText(/Tracking has stopped/)).toBeInTheDocument();
		expect(screen.getByRole("status", { name: "Tracking connection" })).toHaveTextContent("Closed");
		await new Promise(resolve => setTimeout(resolve, 50));
		expect(fetchMock.mock.calls.filter(([path]) => String(path).endsWith("/track"))).toHaveLength(1);
	});

	it("does not reconnect when tracking is not authorized", async () => {
		const fetchMock = stubTracking(() => jsonResponse({ code: "ORDER_NOT_FOUND",
			message: "The requested order does not exist." }, 404));
		await openWorkflow("/customer/orders/order-1/track");
		await waitFor(() => expect(screen.getByRole("status", { name: "Tracking connection" }))
			.toHaveTextContent("Error"));
		await new Promise(resolve => setTimeout(resolve, 50));
		expect(fetchMock.mock.calls.filter(([path]) => String(path).endsWith("/track"))).toHaveLength(1);
	});
});
