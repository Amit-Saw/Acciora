import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { errorMessage, QueryFeedback } from "../../shared/components/QueryFeedback";
import { Button, Card } from "../../shared/components/ui";
import { acceptOffer, useRiderId, useRiderOffers } from "./riderApi";
import { isExpired, OfferCountdown } from "./OfferCountdown";

export function RiderOffersPage() {
	const riderId = useRiderId();
	const cache = useQueryClient();
	const offers = useRiderOffers(riderId);
	const [feedback, setFeedback] = useState<{ offerId: string; message: string; error: boolean } | null>(null);
	const acceptance = useMutation({
		mutationFn: (offerId: string) => acceptOffer(riderId, offerId),
		onSuccess: (result, offerId) => {
			setFeedback({ offerId, error: false,
				message: `Offer accepted. Assignment ${result.assignment_id} is now active.` });
			invalidateRiderState(cache);
		},
		onError: (error, offerId) => {
			setFeedback({ offerId, error: true, message: errorMessage(error) });
			invalidateRiderState(cache);
		}
	});

	return <div className="space-y-5">
		<header><h1 className="text-2xl font-semibold">Pending offers</h1>
			<p className="text-sm text-muted">Polled from backend dispatch every two seconds while this page is open.</p></header>
		<QueryFeedback pending={offers.isPending} error={offers.error} retry={() => { void offers.refetch(); }} />
		{offers.data && !offers.isError && (offers.data.offers.length === 0
			? <p className="text-muted">No actionable offers right now.</p>
			: <div className="grid gap-4 lg:grid-cols-2">{offers.data.offers.map(offer => {
				const expired = isExpired(offer.expires_at);
				const pending = acceptance.isPending && acceptance.variables === offer.offer_id;
				return <Card key={offer.offer_id} title={offer.order_id}>
					<dl className="grid grid-cols-2 gap-2 text-sm">
						<dt className="text-muted">Pickup</dt><dd>{offer.pickup.lat}, {offer.pickup.lng}</dd>
						<dt className="text-muted">Distance</dt><dd>{Math.round(offer.distance_meters)} m</dd>
						<dt className="text-muted">Expires</dt><dd><OfferCountdown expiresAt={offer.expires_at} /></dd>
					</dl>
					<Button className="mt-4" disabled={expired || pending}
						onClick={() => { setFeedback(null); acceptance.mutate(offer.offer_id); }}>
						{pending ? "Accepting…" : expired ? "Offer expired" : "Accept offer"}
					</Button>
					{feedback?.offerId === offer.offer_id && <p role={feedback.error ? "alert" : "status"}
						className={`mt-3 text-sm ${feedback.error ? "text-danger" : "text-success"}`}>{feedback.message}</p>}
				</Card>;
			})}</div>)}
	</div>;
}

export function invalidateRiderState(cache: ReturnType<typeof useQueryClient>) {
	void cache.invalidateQueries({ queryKey: ["rider"] });
	void cache.invalidateQueries({ queryKey: ["rider-offers"] });
	void cache.invalidateQueries({ queryKey: ["rider-assignments"] });
	void cache.invalidateQueries({ queryKey: ["orders"] });
}
