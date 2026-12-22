import { useRef, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import { QueryFeedback, errorMessage } from "../../shared/components/QueryFeedback";
import { Button, Card, Field } from "../../shared/components/ui";
import { useRestaurant } from "../restaurants/restaurantApi";
import { createOrder } from "./orderApi";
import type { CreateOrder } from "./types";

export function CreateOrderPage() {
	const [params] = useSearchParams();
	const restaurantId = params.get("restaurant") ?? "";
	const restaurant = useRestaurant(restaurantId);
	const navigate = useNavigate();
	const cache = useQueryClient();
	const [total, setTotal] = useState("");
	const [lat, setLat] = useState("");
	const [lng, setLng] = useState("");
	const [address, setAddress] = useState("");
	const [errors, setErrors] = useState<Record<string, string>>({});
	const [failure, setFailure] = useState<string | null>(null);
	const [pending, setPending] = useState(false);
	const [locked, setLocked] = useState(false);
	const busy = useRef(false);
	const attempt = useRef<{ key: string; payload: CreateOrder } | null>(null);

	async function submit(event: React.FormEvent<HTMLFormElement>) {
		event.preventDefault();
		if (busy.current || !restaurant.data?.accepting_orders) return;
		if (!attempt.current) {
			const next: Record<string, string> = {};
			if (!/^(?:0|[1-9]\d{0,9})(?:\.\d{1,2})?$/.test(total.trim())) {
				next.total = "Enter a non-negative amount with at most two decimal places.";
			}
			if (!lat.trim() || !Number.isFinite(Number(lat)) || Math.abs(Number(lat)) > 90) {
				next.lat = "Latitude must be between -90 and 90.";
			}
			if (!lng.trim() || !Number.isFinite(Number(lng)) || Math.abs(Number(lng)) > 180) {
				next.lng = "Longitude must be between -180 and 180.";
			}
			setErrors(next);
			if (Object.keys(next).length > 0) return;
			attempt.current = {
				key: crypto.randomUUID(),
				payload: {
					restaurant_id: restaurantId, total: Number(total), delivery_lat: Number(lat), delivery_lng: Number(lng),
					...(address.trim() ? { delivery_address: address.trim() } : {})
				}
			};
			setLocked(true);
		}
		busy.current = true;
		setPending(true);
		setFailure(null);
		try {
			const order = await createOrder(attempt.current.payload, attempt.current.key);
			void cache.invalidateQueries({ queryKey: ["orders"] });
			navigate(`/customer/orders/${encodeURIComponent(order.id)}`);
		}
		catch (error) {
			setFailure(errorMessage(error));
		}
		finally {
			busy.current = false;
			setPending(false);
		}
	}

	return <div className="max-w-xl space-y-5">
		<header><h1 className="text-2xl font-semibold">Create order</h1>
			<p className="text-sm text-muted">Demonstration order entry, not a commercial shopping cart.</p></header>
		{!restaurantId ? <Link to="/customer/restaurants" className="text-accent underline">Choose a restaurant first</Link> : <>
			<QueryFeedback pending={restaurant.isPending} error={restaurant.error} retry={() => { void restaurant.refetch(); }} />
			{restaurant.data && !restaurant.isError && <Card title={restaurant.data.name}>
				{!restaurant.data.accepting_orders ? <p role="alert">This restaurant is not accepting orders.</p> :
					<form className="space-y-4" noValidate onSubmit={event => { void submit(event); }}>
						{failure && <div role="alert" className="space-y-2 text-sm">
							<p className="text-danger">{failure}</p>
							<p>The earlier request may still have succeeded. Retry uses the same request identity and content.</p>
						</div>}
						<Field id="total" label="Order total (INR)" inputMode="decimal" value={total}
							disabled={locked} error={errors.total} onChange={event => setTotal(event.target.value)} />
						<Field id="latitude" label="Delivery latitude" inputMode="decimal" value={lat}
							disabled={locked} error={errors.lat} onChange={event => setLat(event.target.value)} />
						<Field id="longitude" label="Delivery longitude" inputMode="decimal" value={lng}
							disabled={locked} error={errors.lng} onChange={event => setLng(event.target.value)} />
						<Field id="address" label="Delivery address (optional)" value={address} maxLength={500}
							disabled={locked} onChange={event => setAddress(event.target.value)} />
						<Button type="submit" disabled={pending}>{pending ? "Submitting…" : locked ? "Retry same order" : "Place order"}</Button>
						{locked && !pending && <Button type="button" variant="secondary" className="ml-2" onClick={() => {
							if (!window.confirm("The earlier request may have succeeded. Check your order history before starting a different order. Continue?")) return;
							attempt.current = null; setLocked(false); setFailure(null); setErrors({});
						}}>Start a different order</Button>}
						<p className="text-sm text-muted">Payment is confirmed only through the signed backend webhook or approved simulator.</p>
					</form>}
				{!locked && <Link to="/customer/restaurants" className="mt-4 inline-block text-sm text-accent underline">Choose another restaurant</Link>}
			</Card>}
		</>}
	</div>;
}
