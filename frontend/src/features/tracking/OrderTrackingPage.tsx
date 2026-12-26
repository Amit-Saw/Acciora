import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useOrder } from "../orders/orderApi";
import { isStale, ORDER_TIMELINE } from "./trackingState";
import { TrackingMap } from "./TrackingMap";
import { useOrderTracking } from "./useOrderTracking";

const CONNECTION_LABEL = {
	connecting: "Connecting", open: "Live", reconnecting: "Reconnecting",
	closed: "Closed", error: "Error"
} as const;

export function OrderTrackingPage() {
	const { id = "" } = useParams();
	const order = useOrder(id);
	const { state, connection } = useOrderTracking(id);
	const [now, setNow] = useState(() => Date.now());
	useEffect(() => {
		const timer = setInterval(() => setNow(Date.now()), 1_000);
		return () => clearInterval(timer);
	}, []);
	const stale = !state.terminal && connection === "open" && isStale(state.lastEventAt, now);
	const badge = stale ? "Stale" : CONNECTION_LABEL[connection];

	return <div className="space-y-5">
		<header className="flex flex-wrap items-center justify-between gap-3">
			<div><h1 className="text-2xl font-semibold">Order tracking</h1>
				<p className="break-all text-sm text-muted">{id}</p></div>
			<span role="status" aria-label="Tracking connection"
				className={`rounded-full border border-border px-3 py-1 text-sm ${stale || connection === "error" ? "text-danger" : "text-muted"}`}>
				{badge}
			</span>
		</header>
		{state.streamError && <p role="alert" className="rounded-lg border border-border bg-surface p-3 text-sm text-danger">
			{state.streamError}
		</p>}
		<div className="grid gap-4 lg:grid-cols-[2fr_1fr]">
			<TrackingMap
				rider={state.riderLocation ? { lat: state.riderLocation.lat, lng: state.riderLocation.lng } : null}
				pickup={order.data ? { lat: order.data.pickup.lat, lng: order.data.pickup.lng } : null}
				delivery={order.data ? { lat: order.data.delivery.lat, lng: order.data.delivery.lng } : null} />
			<section className="space-y-4 rounded-xl border border-border bg-surface p-5">
				<Measurement label="Current status">{state.status ?? "Waiting for snapshot…"}</Measurement>
				<Measurement label="ETA">{etaLabel(state)}</Measurement>
				<Measurement label="Rider">{state.riderId === null ? "Not assigned"
					: state.riderLocation === null ? `${state.riderId} (location pending)`
						: `${state.riderId} · ${state.riderLocation.online ? "online" : "offline"}`}</Measurement>
				<Measurement label="Last update">{state.lastEventAt
					? new Date(state.lastEventAt).toLocaleTimeString() : "No events yet"}</Measurement>
				{stale && <p className="text-sm text-danger">No recent update from the server. Information may be stale.</p>}
				{state.riderLocation !== null && !state.riderLocation.online &&
					<p className="text-sm text-warning">The rider is offline; the last known location is shown.</p>}
				{state.paymentStatus !== null && <Measurement label="Payment">{state.paymentStatus}</Measurement>}
			</section>
		</div>
		<Timeline status={state.status} />
		{state.terminal && <p className="text-sm text-muted">
			This order reached a terminal state. Tracking has stopped and will not reconnect.
		</p>}
		<Link className="text-sm text-accent underline" to="/customer/orders">Back to orders</Link>
	</div>;
}

function Measurement({ label, children }: { label: string; children: React.ReactNode }) {
	return <div><p className="text-xs uppercase tracking-wide text-muted">{label}</p>
		<p className="break-all text-sm">{children}</p></div>;
}

function etaLabel(state: ReturnType<typeof useOrderTracking>["state"]): string {
	if (state.etaMinutes === null) {
		return state.etaAvailability === "UNAVAILABLE" ? "Unavailable" : "Not available yet";
	}
	const arrival = state.estimatedArrivalAt ? ` · arrives ${new Date(state.estimatedArrivalAt).toLocaleTimeString()}` : "";
	const quality = state.etaAvailability && state.etaAvailability !== "AVAILABLE" ? ` (${state.etaAvailability})` : "";
	return `${state.etaMinutes} minutes${arrival} · approximate${quality}`;
}

function Timeline({ status }: { status: string | null }) {
	if (status === "CANCELLED") {
		return <section aria-label="Order timeline" className="rounded-xl border border-border bg-surface p-4">
			<p className="text-sm font-medium text-danger">Order cancelled</p></section>;
	}
	const current = ORDER_TIMELINE.indexOf(status as typeof ORDER_TIMELINE[number]);
	return <section aria-label="Order timeline" className="rounded-xl border border-border bg-surface p-4">
		<ol className="flex flex-wrap items-center gap-2 text-sm">
			{ORDER_TIMELINE.map((step, index) => <li key={step} className="flex items-center gap-2">
				<span aria-current={index === current ? "step" : undefined}
					className={`rounded-full px-3 py-1 ${index <= current ? "bg-accent text-background"
						: "bg-elevated text-muted"}`}>{step.replaceAll("_", " ")}</span>
				{index < ORDER_TIMELINE.length - 1 && <span aria-hidden="true" className="text-muted">→</span>}
			</li>)}
		</ol>
	</section>;
}
