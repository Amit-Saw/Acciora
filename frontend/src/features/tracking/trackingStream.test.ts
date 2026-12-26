import { describe, expect, it, vi } from "vitest";
import { startTrackingStream } from "./trackingStream";
import type { ConnectionState } from "./trackingStream";
import type { SseEvent } from "./sseParser";

vi.mock("../../shared/config/env", () => ({ API_BASE_URL: "https://api.example.test" }));

const encoder = new TextEncoder();

interface Controlled {
	body: ReadableStream<Uint8Array>;
	send: (text: string) => void;
	fail: () => void;
}

function controlled(): Controlled {
	let controller!: ReadableStreamDefaultController<Uint8Array>;
	const body = new ReadableStream<Uint8Array>({ start(inner) { controller = inner; } });
	return { body, send: text => controller.enqueue(encoder.encode(text)),
		fail: () => controller.error(new Error("connection lost")) };
}

function response(body: ReadableStream<Uint8Array> | null, status = 200): Response {
	return { ok: status >= 200 && status < 300, status, body } as unknown as Response;
}

function open(fetchImpl: typeof fetch, overrides: Partial<Parameters<typeof startTrackingStream>[0]> = {}) {
	const events: SseEvent[] = [];
	const connections: ConnectionState[] = [];
	const streamHandle = startTrackingStream({
		orderId: "order-1",
		token: "token",
		onEvent: event => events.push(event),
		onConnection: state => connections.push(state),
		isTerminal: () => false,
		baseDelayMs: 5,
		maxDelayMs: 20,
		fetchImpl,
		...overrides
	});
	return { events, connections, streamHandle };
}

const snapshot = (status = "ACCEPTED") =>
	`event: snapshot\ndata: {"order_id":"order-1","status":"${status}","order_version":1}\n\n`;

describe("tracking stream", () => {
	it("sends authenticated SSE headers and receives events", async () => {
		const source = controlled();
		const fetchImpl = vi.fn(async () => response(source.body));
		const { events, connections, streamHandle } = open(fetchImpl);
		source.send(snapshot());
		await vi.waitFor(() => expect(events).toHaveLength(1));
		const [url, init] = fetchImpl.mock.calls[0] as unknown as [string, RequestInit];
		expect(String(url)).toBe("https://api.example.test/api/orders/order-1/track");
		const headers = new Headers(init.headers);
		expect(headers.get("Authorization")).toBe("Bearer token");
		expect(headers.get("Accept")).toBe("text/event-stream");
		await vi.waitFor(() => expect(connections).toContain("open"));
		streamHandle.close();
	});

	it("reconnects after an interruption and restores from the next snapshot", async () => {
		const first = controlled();
		const second = controlled();
		let calls = 0;
		const fetchImpl = vi.fn(async () => response((++calls === 1 ? first : second).body));
		const { events, connections, streamHandle } = open(fetchImpl);
		first.send(snapshot("ACCEPTED"));
		first.fail();
		await vi.waitFor(() => expect(fetchImpl).toHaveBeenCalledTimes(2));
		second.send(snapshot("READY"));
		await vi.waitFor(() => expect(events.at(-1)?.event).toBe("snapshot"));
		await vi.waitFor(() => expect(JSON.parse(events.at(-1)!.data).status).toBe("READY"));
		expect(connections).toContain("reconnecting");
		streamHandle.close();
	});

	it("stops permanently once the order is terminal", async () => {
		const source = controlled();
		const fetchImpl = vi.fn(async () => response(source.body));
		const { connections } = open(fetchImpl);
		source.send(snapshot("PICKED_UP"));
		source.send("event: order_status\ndata: {\"status\":\"DELIVERED\",\"order_version\":2}\n\n");
		await vi.waitFor(() => expect(connections.at(-1)).toBe("closed"));
		await new Promise(resolve => setTimeout(resolve, 60));
		expect(fetchImpl).toHaveBeenCalledTimes(1);
	});

	it("signals unauthorized responses to the authentication owner", async () => {
		const onUnauthorized = vi.fn();
		const fetchImpl = vi.fn(async () => response(null, 401));
		const { connections } = open(fetchImpl, { onUnauthorized });
		await vi.waitFor(() => expect(onUnauthorized).toHaveBeenCalledOnce());
		expect(connections.at(-1)).toBe("closed");
	});

	it("does not reconnect after a non-retryable stream error", async () => {
		const source = controlled();
		const fetchImpl = vi.fn(async () => response(source.body));
		const { connections } = open(fetchImpl);
		source.send("event: stream_error\ndata: {\"code\":\"TRACKING_UNAVAILABLE\",\"retryable\":false}\n\n");
		await vi.waitFor(() => expect(connections.at(-1)).toBe("closed"));
		await new Promise(resolve => setTimeout(resolve, 60));
		expect(fetchImpl).toHaveBeenCalledTimes(1);
	});

	it("retries after a retryable stream error", async () => {
		const first = controlled();
		const second = controlled();
		let calls = 0;
		const fetchImpl = vi.fn(async () => response((++calls === 1 ? first : second).body));
		const { events, streamHandle } = open(fetchImpl);
		first.send("event: stream_error\ndata: {\"retryable\":true}\n\n");
		await vi.waitFor(() => expect(fetchImpl).toHaveBeenCalledTimes(2));
		second.send(snapshot());
		await vi.waitFor(() => expect(events.filter(event => event.event === "snapshot")).toHaveLength(1));
		streamHandle.close();
	});

	it("stops reconnecting after an authorization failure", async () => {
		const fetchImpl = vi.fn(async () => response(null, 404));
		const { connections } = open(fetchImpl);
		await vi.waitFor(() => expect(connections.at(-1)).toBe("error"));
		await new Promise(resolve => setTimeout(resolve, 60));
		expect(fetchImpl).toHaveBeenCalledTimes(1);
	});
});
