import { afterEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useLocationSharing } from "./useLocationSharing";

function Harness({ intervalMs = 40, simulated = { lat: "21.5", lng: "79.5" } }:
	{ intervalMs?: number; simulated?: { lat: string; lng: string } }) {
	const sharing = useLocationSharing("rider-1", simulated, intervalMs);
	return <div>
		<button onClick={sharing.startSimulated}>start simulated</button>
		<button onClick={sharing.startDevice}>start device</button>
		<button onClick={sharing.stop}>stop</button>
		<p role="status">{sharing.mode}</p>
		{sharing.error && <p role="alert">{sharing.error}</p>}
	</div>;
}

function locationMock(handler: () => Promise<Response> | Response) {
	const fetchMock = vi.fn(async (input: string | URL | Request, init?: RequestInit) => {
		if (String(input).endsWith("/location") && init?.method === "POST") return handler();
		throw new Error(`Unexpected request: ${input}`);
	});
	vi.stubGlobal("fetch", fetchMock);
	return fetchMock;
}

const ok = () => new Response(JSON.stringify({ riderId: "rider-1", lat: 21.5, lng: 79.5, online: true,
	updatedAt: "now" }), { status: 200, headers: { "Content-Type": "application/json" } });

describe("useLocationSharing", () => {
	afterEach(() => {
		vi.useRealTimers();
	});

	it("submits immediately, repeats on the interval and stops when asked", async () => {
		const fetchMock = locationMock(ok);
		render(<Harness />);
		await userEvent.click(screen.getByRole("button", { name: "start simulated" }));
		await waitFor(() => expect(fetchMock.mock.calls.length).toBeGreaterThanOrEqual(2));
		await userEvent.click(screen.getByRole("button", { name: "stop" }));
		const count = fetchMock.mock.calls.length;
		await new Promise(resolve => setTimeout(resolve, 150));
		expect(fetchMock.mock.calls.length).toBe(count);
	});

	it("never overlaps an in-flight submission", async () => {
		let resolve!: (response: Response) => void;
		const fetchMock = locationMock(() => new Promise<Response>(done => { resolve = done; }));
		render(<Harness />);
		await userEvent.click(screen.getByRole("button", { name: "start simulated" }));
		await new Promise(done => setTimeout(done, 180));
		expect(fetchMock).toHaveBeenCalledTimes(1);
		resolve(ok());
	});

	it("surfaces rejected coordinates without sending them", async () => {
		const fetchMock = locationMock(ok);
		render(<Harness simulated={{ lat: "abc", lng: "79.5" }} />);
		await userEvent.click(screen.getByRole("button", { name: "start simulated" }));
		expect(await screen.findByRole("alert")).toHaveTextContent("Enter valid simulated coordinates");
		expect(fetchMock).not.toHaveBeenCalled();
	});

	it("reports location API failures honestly", async () => {
		locationMock(() => new Response(JSON.stringify({ code: "LOCATION_SERVICE_UNAVAILABLE",
			message: "The location service is temporarily unavailable." }), { status: 503,
			headers: { "Content-Type": "application/json" } }));
		render(<Harness />);
		await userEvent.click(screen.getByRole("button", { name: "start simulated" }));
		expect(await screen.findByRole("alert")).toHaveTextContent("temporarily unavailable");
	});

	it("uses device geolocation when permitted", async () => {
		const getCurrentPosition = vi.fn((success: PositionCallback) => success({
			coords: { latitude: 12.5, longitude: 34.5 } as GeolocationCoordinates
		} as GeolocationPosition));
		Object.defineProperty(navigator, "geolocation", { configurable: true, value: { getCurrentPosition } });
		const fetchMock = locationMock(ok);
		render(<Harness />);
		await userEvent.click(screen.getByRole("button", { name: "start device" }));
		await waitFor(() => expect(fetchMock).toHaveBeenCalled());
		expect(JSON.parse(String(fetchMock.mock.calls[0][1]?.body))).toEqual({ lat: 12.5, lng: 34.5 });
		expect(getCurrentPosition).toHaveBeenCalled();
	});

	it("explains denied device permission and suggests the labeled simulation", async () => {
		Object.defineProperty(navigator, "geolocation", { configurable: true, value: {
			getCurrentPosition: (_success: PositionCallback, failure: PositionErrorCallback) =>
				failure({ code: 1 } as GeolocationPositionError)
		} });
		render(<Harness />);
		await userEvent.click(screen.getByRole("button", { name: "start device" }));
		expect(await screen.findByRole("alert")).toHaveTextContent("denied");
	});
});
