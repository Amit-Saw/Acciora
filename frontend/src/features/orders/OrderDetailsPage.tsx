import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useAuth } from "../auth/AuthContext";
import { ApiError } from "../../shared/api/client";
import { errorMessage, QueryFeedback } from "../../shared/components/QueryFeedback";
import { Button, Card } from "../../shared/components/ui";
import { useOrder, updateOrder } from "./orderApi";
import { money } from "./OrderTable";
import { statusLabel } from "./types";
import type { OrderStatus } from "./types";

export function OrderDetailsPage() {
	const { id = "" } = useParams();
	const { user } = useAuth();
	const query = useOrder(id);
	const cache = useQueryClient();
	const [failure, setFailure] = useState<string | null>(null);
	const mutation = useMutation({
		mutationFn: (status: OrderStatus) => updateOrder(id, status),
		onSuccess: order => {
			cache.setQueryData(["order", user?.id, id], order);
			void cache.invalidateQueries({ queryKey: ["orders"] });
			setFailure(null);
		},
		onError: error => {
			setFailure(error instanceof ApiError && error.status === 409
				? `The order changed. Refreshing authoritative state. ${errorMessage(error)}`
				: errorMessage(error));
			void cache.invalidateQueries({ queryKey: ["order", user?.id, id] });
			void cache.invalidateQueries({ queryKey: ["orders"] });
		}
	});
	const order = query.data;
	const restaurant = user?.role === "RESTAURANT";
	const cancellable = order && (restaurant
		? order.status === "PLACED" || order.status === "ACCEPTED"
		: user?.role === "CUSTOMER" && order.status === "PLACED");

	return <div className="max-w-4xl space-y-5">
		<header><h1 className="text-2xl font-semibold">Order details</h1>
			<p className="break-all text-sm text-muted">{id}</p></header>
		<QueryFeedback pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} />
		{failure && <p role="alert" className="rounded-lg border border-border bg-surface p-3 text-sm text-danger">{failure}</p>}
		{order && !query.isError && <>
			<div className="grid gap-4 md:grid-cols-2">
				<Card title="Current state">
					<dl className="grid grid-cols-2 gap-2 text-sm">
						<dt className="text-muted">Order status</dt><dd data-order-status>{statusLabel(order.status)}</dd>
						<dt className="text-muted">Payment</dt><dd>{statusLabel(order.payment_status)}</dd>
						<dt className="text-muted">Total</dt><dd>{money(order)}</dd>
						<dt className="text-muted">Restaurant</dt><dd className="break-all">{order.restaurant_id}</dd>
					</dl>
				</Card>
				<Card title="Delivery">
					<p className="text-sm">{order.delivery.address ?? "No delivery address supplied"}</p>
					<p className="mt-2 text-sm text-muted">Coordinates: {order.delivery.lat}, {order.delivery.lng}</p>
					<p className="text-sm text-muted">Pickup: {order.pickup.lat}, {order.pickup.lng}</p>
				</Card>
			</div>
			<Card title="Lifecycle">
				<ol className="space-y-2 text-sm">
					{[
						["Placed", order.created_at], ["Accepted", order.accepted_at], ["Ready", order.ready_at],
						["Picked up", order.picked_up_at], ["Delivered", order.delivered_at], ["Cancelled", order.cancelled_at]
					].filter(([, time]) => time).map(([label, time]) =>
						<li key={label} className="flex flex-wrap justify-between gap-2">
							<span>{label}</span><time dateTime={time!} className="text-muted">{new Date(time!).toLocaleString()}</time>
						</li>)}
				</ol>
			</Card>
			<Card title="Actions">
				<div className="flex flex-wrap items-center gap-3">
					{restaurant && order.status === "PLACED" && order.payment_status !== "PAID" &&
						<p className="text-sm text-muted">Awaiting verified payment</p>}
					{restaurant && order.status === "PLACED" && order.payment_status === "PAID" &&
						<Button disabled={mutation.isPending} onClick={() => mutation.mutate("ACCEPTED")}>Accept order</Button>}
					{restaurant && order.status === "ACCEPTED" &&
						<Button disabled={mutation.isPending} onClick={() => mutation.mutate("READY")}>Mark ready</Button>}
					{cancellable && <Button variant="danger" disabled={mutation.isPending} onClick={() => {
						if (window.confirm("Cancel this order? The backend will verify whether cancellation is still permitted.")) {
							mutation.mutate("CANCELLED");
						}
					}}>Cancel order</Button>}
					<Button variant="secondary" disabled={query.isFetching || mutation.isPending}
						onClick={() => { void query.refetch(); }}>Refresh details</Button>
					{!restaurant && order.status !== "DELIVERED" && order.status !== "CANCELLED" &&
						<Link className="text-sm text-accent underline" to={`/customer/orders/${order.id}/track`}>Track order</Link>}
					{mutation.isPending && <span role="status" className="text-sm text-muted">Updating order…</span>}
				</div>
				{order.payment_status !== "PAID" && <p className="mt-3 text-sm text-muted">
					Payment is pending. Only the signed backend webhook or approved simulator can confirm payment.
				</p>}
				<p className="mt-3 text-xs text-muted">Actions follow the approved lifecycle; the backend revalidates every request.</p>
			</Card>
		</>}
		<Link className="text-sm text-accent underline" to={restaurant ? "/restaurant/orders" : "/customer/orders"}>Back to orders</Link>
	</div>;
}
