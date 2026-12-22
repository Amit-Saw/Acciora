import { useState } from "react";
import { Link } from "react-router-dom";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { errorMessage, QueryFeedback } from "../../shared/components/QueryFeedback";
import { Button, Card, Field } from "../../shared/components/ui";
import { useRiderAssignments, useRiderOffers, useRiderProfile, setAvailability, useRiderId } from "./riderApi";
import { OfferCountdown } from "./OfferCountdown";
import { useLocationSharing } from "./useLocationSharing";

export function RiderDashboardPage() {
	const riderId = useRiderId();
	const cache = useQueryClient();
	const profile = useRiderProfile(riderId);
	const offers = useRiderOffers(riderId);
	const assignments = useRiderAssignments(riderId);
	const [simulated, setSimulated] = useState({ lat: "21.1459", lng: "79.0883" });
	const sharing = useLocationSharing(riderId, simulated);
	const availability = useMutation({
		mutationFn: (available: boolean) => setAvailability(riderId, available),
		onSuccess: () => { void cache.invalidateQueries({ queryKey: ["rider"] }); }
	});
	const active = assignments.data?.assignments.filter(assignment => assignment.status === "ACTIVE") ?? [];

	return <div className="space-y-5">
		<header><h1 className="text-2xl font-semibold">Rider dashboard</h1>
			<p className="text-sm text-muted">Online presence and availability are separate; both are shown from backend state.</p></header>
		<QueryFeedback pending={profile.isPending} error={profile.error} retry={() => { void profile.refetch(); }} />
		{profile.data && !profile.isError && <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
			{[["Online", profile.data.online ? "Online" : "Offline"],
				["Capacity", String(profile.data.capacity)],
				["Active assignments", String(profile.data.active_assignments)],
				["Remaining capacity", String(profile.data.available_capacity)]].map(([label, value]) =>
				<Card key={label} title={label}><p className="text-2xl font-semibold">{value}</p></Card>)}
		</div>}
		{profile.data && <Card title="Availability">
			<p className="mb-3 text-sm text-muted">Latest location update: {profile.data.last_seen_at
				? new Date(profile.data.last_seen_at).toLocaleString() : "none"}</p>
			<Button disabled={availability.isPending}
				onClick={() => availability.mutate(!profile.data.available)}>
				{availability.isPending ? "Updating…" : profile.data.available ? "Go unavailable" : "Go available"}
			</Button>
			{availability.error && <p role="alert" className="mt-2 text-sm text-danger">{errorMessage(availability.error)}</p>}
		</Card>}
		<Card title="Location sharing">
			<p className="mb-3 text-sm text-muted">Updates are sent every five seconds while sharing and stop on logout.</p>
			<div className="flex flex-wrap items-end gap-3">
				<Field id="sim-lat" label="Simulated latitude" value={simulated.lat}
					onChange={event => setSimulated({ ...simulated, lat: event.target.value })} />
				<Field id="sim-lng" label="Simulated longitude" value={simulated.lng}
					onChange={event => setSimulated({ ...simulated, lng: event.target.value })} />
				<Button variant="secondary" onClick={sharing.startSimulated}>Share simulated location</Button>
				<Button variant="secondary" onClick={sharing.startDevice}>Use device location</Button>
				{sharing.mode !== "off" && <Button variant="danger" onClick={sharing.stop}>Stop sharing</Button>}
			</div>
			<p role="status" className="mt-3 text-sm">
				{sharing.mode === "off" ? "Location sharing is off."
					: sharing.mode === "device" ? "Sharing actual device location." : "Sharing simulated location (not device)."}
				{sharing.lastSentAt && ` Last sent ${new Date(sharing.lastSentAt).toLocaleTimeString()} at ${sharing.lastPosition?.lat}, ${sharing.lastPosition?.lng}.`}
			</p>
			{sharing.error && <p role="alert" className="mt-2 text-sm text-danger">{sharing.error}</p>}
		</Card>
		<div className="grid gap-4 md:grid-cols-2">
			<Card title="Pending offers">
				<QueryFeedback pending={offers.isPending} error={offers.error} retry={() => { void offers.refetch(); }} />
				{offers.data && !offers.isError && <>
					<p className="text-sm text-muted">{offers.data.offers.length} actionable offers</p>
					<ul className="mt-2 space-y-2 text-sm">{offers.data.offers.slice(0, 3).map(offer =>
						<li key={offer.offer_id} className="flex justify-between gap-2">
							<span className="break-all">{offer.order_id}</span><OfferCountdown expiresAt={offer.expires_at} />
						</li>)}</ul>
					<Link className="mt-3 inline-block text-sm text-accent underline" to="/rider/offers">Open offers</Link>
				</>}
			</Card>
			<Card title="Active assignments">
				<QueryFeedback pending={assignments.isPending} error={assignments.error} retry={() => { void assignments.refetch(); }} />
				{assignments.data && !assignments.isError && <>
					<p className="text-sm text-muted">{active.length} active on this loaded page</p>
					<ul className="mt-2 space-y-2 text-sm">{active.slice(0, 3).map(assignment =>
						<li key={assignment.id} className="flex justify-between gap-2">
							<span className="break-all">{assignment.order_id}</span><span>{assignment.order_status}</span>
						</li>)}</ul>
					<Link className="mt-3 inline-block text-sm text-accent underline" to="/rider/assignments">Open assignments</Link>
				</>}
			</Card>
		</div>
	</div>;
}
