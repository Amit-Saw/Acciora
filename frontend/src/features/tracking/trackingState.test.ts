import { describe, expect, it } from "vitest";
import { applyTrackingEvent, initialTrackingState, isStale } from "./trackingState";
import type { TrackingState } from "./trackingState";
import type { SseEvent } from "./sseParser";

function event(name: string, data: unknown): SseEvent {
	return { id: null, event: name, data: JSON.stringify(data) };
}

function snapshot(overrides: Record<string, unknown> = {}): TrackingState {
	return applyTrackingEvent(initialTrackingState, event("snapshot", {
		order_id: "order-1", status: "ACCEPTED", payment_status: "PAID", rider_id: "rider-1",
		rider_location: { lat: 21.1, lng: 79.1, updated_at: "2026-12-22T10:00:00Z", online: true, sequence: 4 },
		eta_minutes: 12, estimated_arrival_at: "2026-12-22T10:30:00Z", eta_availability: "AVAILABLE",
		order_version: 3, timestamp: "2026-12-22T10:10:00Z", ...overrides
	}));
}

describe("tracking state reconciliation", () => {
	it("applies the authoritative snapshot", () => {
		const state = snapshot();
		expect(state).toMatchObject({ orderId: "order-1", status: "ACCEPTED", paymentStatus: "PAID",
			riderId: "rider-1", etaMinutes: 12, orderVersion: 3, terminal: false, lastEventAt: "2026-12-22T10:10:00Z" });
		expect(state.riderLocation).toMatchObject({ lat: 21.1, lng: 79.1, sequence: 4, online: true });
	});

	it("never regresses to an older snapshot or order version", () => {
		const current = snapshot();
		expect(applyTrackingEvent(current, event("snapshot", {
			order_id: "order-1", status: "PLACED", order_version: 2, timestamp: "2026-12-22T10:11:00Z"
		}))).toBe(current);
		expect(applyTrackingEvent(current, event("order_status", {
			status: "PLACED", order_version: 2
		}))).toBe(current);
		expect(applyTrackingEvent(current, event("order_status", {
			status: "READY", order_version: 4, timestamp: "2026-12-22T10:12:00Z"
		}))).toMatchObject({ status: "READY", orderVersion: 4 });
	});

	it("orders rider locations by sequence and requires the assigned rider", () => {
		const current = snapshot();
		expect(applyTrackingEvent(current, event("rider_location", {
			rider_id: "other", lat: 1, lng: 1, location_sequence: 99
		}))).toBe(current);
		expect(applyTrackingEvent(current, event("rider_location", {
			rider_id: "rider-1", lat: 2, lng: 2, location_sequence: 4
		}))).toBe(current);
		const moved = applyTrackingEvent(current, event("rider_location", {
			rider_id: "rider-1", lat: 21.2, lng: 79.2, online: true, location_sequence: 5,
			timestamp: "2026-12-22T10:11:00Z"
		}));
		expect(moved.riderLocation).toMatchObject({ lat: 21.2, lng: 79.2, sequence: 5 });
	});

	it("tracks ETA, offline riders, payment and heartbeats", () => {
		let state = snapshot();
		state = applyTrackingEvent(state, event("eta_updated", {
			eta_minutes: 9, estimated_arrival_at: "2026-12-22T10:27:00Z", availability: "STALE",
			timestamp: "2026-12-22T10:12:00Z"
		}));
		expect(state).toMatchObject({ etaMinutes: 9, etaAvailability: "STALE",
			estimatedArrivalAt: "2026-12-22T10:27:00Z" });
		state = applyTrackingEvent(state, event("rider_offline", {
			rider_id: "rider-1", online: false, last_seen_at: "2026-12-22T10:09:00Z",
			timestamp: "2026-12-22T10:13:00Z"
		}));
		expect(state.riderLocation?.online).toBe(false);
		state = applyTrackingEvent(state, event("payment_updated", { payment_status: "PAID" }));
		expect(state.paymentStatus).toBe("PAID");
		state = applyTrackingEvent(state, event("heartbeat", { timestamp: "2026-12-22T10:14:00Z" }));
		expect(state.lastEventAt).toBe("2026-12-22T10:14:00Z");
	});

	it("marks terminal orders and exposes stream errors", () => {
		expect(snapshot({ status: "DELIVERED" }).terminal).toBe(true);
		expect(applyTrackingEvent(snapshot(), event("order_status", { status: "CANCELLED" })).terminal).toBe(true);
		expect(applyTrackingEvent(snapshot(), event("stream_error", {
			message: "Tracking is temporarily unavailable."
		})).streamError).toBe("Tracking is temporarily unavailable.");
	});

	it("tolerates unknown events and malformed data", () => {
		const current = snapshot();
		expect(applyTrackingEvent(current, event("future_event", { anything: true }))).toBe(current);
		expect(applyTrackingEvent(current, { id: null, event: "snapshot", data: "not-json" })).toBe(current);
	});

	it("identifies stale event timestamps against a threshold", () => {
		const now = Date.parse("2026-12-22T10:00:00Z");
		expect(isStale(null, now)).toBe(false);
		expect(isStale("2026-12-22T09:59:50Z", now)).toBe(false);
		expect(isStale("2026-12-22T09:59:00Z", now)).toBe(true);
		expect(isStale("invalid", now)).toBe(false);
	});
});
