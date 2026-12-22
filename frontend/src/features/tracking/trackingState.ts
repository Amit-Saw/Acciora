import type { SseEvent } from "./sseParser";

export interface RiderPosition {
	lat: number;
	lng: number;
	online: boolean;
	updatedAt: string | null;
	sequence: number;
}

export interface TrackingState {
	orderId: string | null;
	status: string | null;
	paymentStatus: string | null;
	riderId: string | null;
	assignmentId: string | null;
	riderLocation: RiderPosition | null;
	etaMinutes: number | null;
	estimatedArrivalAt: string | null;
	etaAvailability: string | null;
	orderVersion: number;
	lastEventAt: string | null;
	terminal: boolean;
	streamError: string | null;
}

export const initialTrackingState: TrackingState = {
	orderId: null, status: null, paymentStatus: null, riderId: null, assignmentId: null,
	riderLocation: null, etaMinutes: null, estimatedArrivalAt: null, etaAvailability: null,
	orderVersion: -1, lastEventAt: null, terminal: false, streamError: null
};

const TERMINAL = new Set(["DELIVERED", "CANCELLED"]);

/**
 * Reconciles one SSE event with the current state. Order versions and rider
 * location sequences only move forward, so a late or replayed event can never
 * regress the UI. Unknown events are tolerated.
 */
export function applyTrackingEvent(state: TrackingState, event: SseEvent): TrackingState {
	let payload: Record<string, unknown>;
	try {
		payload = JSON.parse(event.data) as Record<string, unknown>;
	}
	catch {
		return state;
	}
	const timestamp = typeof payload.timestamp === "string" ? payload.timestamp : null;
	const received = timestamp ?? new Date().toISOString();
	switch (event.event) {
		case "snapshot": {
			const version = number(payload.order_version);
			if (state.orderId !== null && version !== null && version < state.orderVersion) {
				return state;
			}
			const location = riderLocation(payload.rider_location);
			const status = text(payload.status);
			return {
				orderId: text(payload.order_id), status, paymentStatus: text(payload.payment_status),
				riderId: text(payload.rider_id), assignmentId: null, riderLocation: location,
				etaMinutes: number(payload.eta_minutes), estimatedArrivalAt: text(payload.estimated_arrival_at),
				etaAvailability: text(payload.eta_availability), orderVersion: version ?? state.orderVersion,
				lastEventAt: received, terminal: status !== null && TERMINAL.has(status), streamError: null
			};
		}
		case "order_status": {
			const version = number(payload.order_version);
			if (version !== null && version < state.orderVersion) {
				return state;
			}
			const status = text(payload.status) ?? state.status;
			return { ...state, status, orderVersion: version ?? state.orderVersion, lastEventAt: received,
				terminal: status !== null && TERMINAL.has(status) };
		}
		case "rider_assigned":
			return { ...state, riderId: text(payload.rider_id) ?? state.riderId,
				assignmentId: text(payload.assignment_id) ?? state.assignmentId, lastEventAt: received };
		case "rider_location": {
			const riderId = text(payload.rider_id);
			const sequence = number(payload.location_sequence);
			if (riderId === null || riderId !== state.riderId || sequence === null
				|| (state.riderLocation !== null && sequence <= state.riderLocation.sequence)) {
				return state;
			}
			return { ...state, riderLocation: { lat: number(payload.lat) ?? 0, lng: number(payload.lng) ?? 0,
				online: payload.online !== false, updatedAt: timestamp, sequence }, lastEventAt: received };
		}
		case "eta_updated":
			return { ...state, etaMinutes: number(payload.eta_minutes),
				estimatedArrivalAt: text(payload.estimated_arrival_at),
				etaAvailability: text(payload.availability), lastEventAt: received };
		case "rider_offline":
			return { ...state, riderLocation: state.riderLocation === null ? null
				: { ...state.riderLocation, online: false, updatedAt: text(payload.last_seen_at) },
				lastEventAt: received };
		case "payment_updated":
			return { ...state, paymentStatus: text(payload.payment_status) ?? state.paymentStatus,
				lastEventAt: received };
		case "heartbeat":
			return { ...state, lastEventAt: received };
		case "stream_error":
			return { ...state, streamError: text(payload.message) ?? "Tracking is temporarily unavailable." };
		default:
			return state;
	}
}

/** The server sends a heartbeat every 15 seconds; two missed beats mean stale. */
export function isStale(lastEventAt: string | null, now: number, thresholdMs = 35_000): boolean {
	if (lastEventAt === null) {
		return false;
	}
	const timestamp = Date.parse(lastEventAt);
	return Number.isFinite(timestamp) && now - timestamp > thresholdMs;
}

export const ORDER_TIMELINE = ["PLACED", "ACCEPTED", "READY", "PICKED_UP", "DELIVERED"] as const;

function riderLocation(value: unknown): RiderPosition | null {
	if (value === null || typeof value !== "object") {
		return null;
	}
	const location = value as Record<string, unknown>;
	const sequence = number(location.sequence);
	return { lat: number(location.lat) ?? 0, lng: number(location.lng) ?? 0,
		online: location.online !== false, updatedAt: text(location.updated_at), sequence: sequence ?? 0 };
}

function text(value: unknown): string | null {
	return typeof value === "string" ? value : null;
}

function number(value: unknown): number | null {
	return typeof value === "number" && Number.isFinite(value) ? value : null;
}
