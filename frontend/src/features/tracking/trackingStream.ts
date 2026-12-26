import { SseParser } from "./sseParser";
import type { SseEvent } from "./sseParser";
import { API_BASE_URL } from "../../shared/config/env";

export type ConnectionState = "connecting" | "open" | "reconnecting" | "closed" | "error";

export interface TrackingStreamOptions {
	orderId: string;
	token: string;
	onEvent: (event: SseEvent) => void;
	onConnection: (state: ConnectionState) => void;
	/** Terminal orders must stop reconnecting (API_CONTRACT 11.12). */
	isTerminal: () => boolean;
	onUnauthorized?: () => void;
	baseDelayMs?: number;
	maxDelayMs?: number;
	fetchImpl?: typeof fetch;
}

/**
 * Authenticated SSE over fetch: EventSource cannot attach a bearer token.
 * Recovery is snapshot-based with bounded exponential backoff; missed events
 * are not replayed.
 */
export function startTrackingStream(options: TrackingStreamOptions): { close: () => void } {
	const fetchImpl = options.fetchImpl ?? fetch;
	const baseDelayMs = options.baseDelayMs ?? 1_000;
	const maxDelayMs = options.maxDelayMs ?? 10_000;
	let closed = false;
	let attempt = 0;
	let controller: AbortController | null = null;
	let timer: ReturnType<typeof setTimeout> | null = null;

	const finish = (finalState: ConnectionState = "closed") => {
		closed = true;
		if (timer !== null) {
			clearTimeout(timer);
		}
		controller?.abort();
		options.onConnection(finalState);
	};

	const scheduleReconnect = () => {
		if (closed || options.isTerminal()) {
			finish();
			return;
		}
		options.onConnection("reconnecting");
		const delay = Math.min(maxDelayMs, baseDelayMs * 2 ** Math.min(attempt++, 5));
		timer = setTimeout(() => { void connect(); }, delay);
	};

	const connect = async () => {
		if (closed) {
			return;
		}
		controller = new AbortController();
		options.onConnection(attempt === 0 ? "connecting" : "reconnecting");
		try {
			const response = await fetchImpl(`${API_BASE_URL}/api/orders/${encodeURIComponent(options.orderId)}/track`, {
				headers: { Authorization: `Bearer ${options.token}`, Accept: "text/event-stream" },
				signal: controller.signal
			});
			if (response.status === 401) {
				options.onUnauthorized?.();
				finish();
				return;
			}
			if (response.status === 403 || response.status === 404) {
				// Authorization or existence failures are not transient.
				finish("error");
				return;
			}
			if (!response.ok || response.body === null) {
				throw new Error(`Tracking failed with HTTP ${response.status}`);
			}
			options.onConnection("open");
			attempt = 0;
			const reader = response.body.getReader();
			const decoder = new TextDecoder();
			const parser = new SseParser();
			for (;;) {
				const { done, value } = await reader.read();
				if (done || closed) {
					break;
				}
				for (const event of parser.feed(decoder.decode(value, { stream: true }))) {
					if (closed) {
						return;
					}
					options.onEvent(event);
					// Detect terminal state from the event itself: React state may not
					// have re-rendered yet, and a terminal order must never reconnect.
					if (terminalEvent(event) || options.isTerminal()) {
						void reader.cancel().catch(() => undefined);
						finish();
						return;
					}
					if (event.event === "stream_error") {
						if (!retryable(event)) {
							finish();
							return;
						}
						void reader.cancel().catch(() => undefined);
						scheduleReconnect();
						return;
					}
				}
			}
			if (!closed) {
				scheduleReconnect();
			}
		}
		catch {
			if (!closed && controller !== null && !controller.signal.aborted) {
				scheduleReconnect();
			}
		}
	};

	void connect();
	return { close: finish };
}

function retryable(event: SseEvent): boolean {
	try {
		return (JSON.parse(event.data) as { retryable?: boolean }).retryable !== false;
	}
	catch {
		return true;
	}
}

function terminalEvent(event: SseEvent): boolean {
	if (event.event !== "snapshot" && event.event !== "order_status") {
		return false;
	}
	try {
		const status = (JSON.parse(event.data) as { status?: string }).status;
		return status === "DELIVERED" || status === "CANCELLED";
	}
	catch {
		return false;
	}
}
