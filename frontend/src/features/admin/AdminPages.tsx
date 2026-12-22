import { useState } from "react";
import { Pagination, QueryFeedback } from "../../shared/components/QueryFeedback";
import { Card } from "../../shared/components/ui";
import { OrderTable } from "../orders/OrderTable";
import { ORDER_STATUSES, statusLabel } from "../orders/types";
import { useAdminDelays, useAdminOrders, useAdminOverview } from "./adminApi";

const DELAY_REASONS = ["PAYMENT_PENDING", "RESTAURANT_ACCEPTANCE_DELAY", "RESTAURANT_PREPARATION_DELAY",
	"NO_RIDER_AVAILABLE", "DISPATCH_DELAY", "OFFER_TIMEOUT", "PICKUP_DELAY", "RIDER_OFFLINE", "DELIVERY_DELAY"];

export function AdminOverviewPage() {
	const query = useAdminOverview();
	return <div className="space-y-5">
		<header><h1 className="text-2xl font-semibold">Operational overview</h1>
			<p className="text-sm text-muted">Every value comes from backend application state.</p></header>
		<QueryFeedback pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} />
		{query.data && !query.isError && <>
			<section aria-label="Orders"><h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-muted">Orders</h2>
				<div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
					{metric("Total", query.data.orders.total)}{metric("Active", query.data.orders.active)}
					{metric("Delivered", query.data.orders.delivered)}{metric("Cancelled", query.data.orders.cancelled)}
					{metric("Delayed", query.data.orders.delayed)}
				</div></section>
			<section aria-label="Riders"><h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-muted">Riders</h2>
				<div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
					{metric("Total", query.data.riders.total)}{metric("Online", query.data.riders.online)}
					{metric("Available", query.data.riders.available)}
					{metric("Active assignments", query.data.riders.active_assignments)}
					{metric("Total capacity", query.data.riders.total_capacity)}
				</div></section>
			<section aria-label="Dispatch"><h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-muted">Dispatch</h2>
				<div className="grid gap-3 sm:grid-cols-3">
					{metric("Pending jobs", query.data.dispatch.pending_jobs)}
					{metric("Pending offers", query.data.dispatch.pending_offers)}
					{metric("Expired offers", query.data.dispatch.expired_offers)}
				</div></section>
			<section aria-label="Payments"><h2 className="mb-2 text-sm font-semibold uppercase tracking-wide text-muted">Payments</h2>
				<div className="grid gap-3 sm:grid-cols-2">
					{metric("Confirmed orders", query.data.payments.confirmed_orders)}
					{metric("Pending orders", query.data.payments.pending_orders)}
				</div></section>
			<p className="text-xs text-muted">Generated {new Date(query.data.generated_at).toLocaleString()}</p>
		</>}
	</div>;
}

function metric(label: string, value: number) {
	return <Card key={label} title={label}><p className="text-2xl font-semibold">{value}</p></Card>;
}

export function AdminOrdersPage() {
	const [page, setPage] = useState(0);
	const [status, setStatus] = useState("");
	const [payment, setPayment] = useState("");
	const query = useAdminOrders(page, status as never, payment as never);
	return <div className="space-y-5">
		<header><h1 className="text-2xl font-semibold">Operational orders</h1>
			<p className="text-sm text-muted">Filtering and pagination are performed by the backend.</p></header>
		<div className="flex flex-wrap items-end gap-3">
			<label className="flex flex-col gap-1.5 text-sm">Order status
				<select className="rounded-lg border border-border bg-surface p-2" value={status}
					onChange={event => { setStatus(event.target.value); setPage(0); }}>
					<option value="">All statuses</option>
					{ORDER_STATUSES.map(value => <option key={value} value={value}>{statusLabel(value)}</option>)}
				</select></label>
			<label className="flex flex-col gap-1.5 text-sm">Payment status
				<select className="rounded-lg border border-border bg-surface p-2" value={payment}
					onChange={event => { setPayment(event.target.value); setPage(0); }}>
					<option value="">All payments</option><option value="PENDING">Pending</option>
					<option value="PAID">Paid</option>
				</select></label>
		</div>
		<QueryFeedback pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} />
		{query.data && !query.isError && <>
			<OrderTable orders={query.data.orders} linkToDetails={false} />
			<Pagination page={query.data.page} pages={query.data.total_pages} total={query.data.total_elements}
				pending={query.isFetching} onPage={setPage} />
		</>}
	</div>;
}

export function AdminDelaysPage() {
	const [page, setPage] = useState(0);
	const [reason, setReason] = useState("");
	const query = useAdminDelays(page, reason);
	return <div className="space-y-5">
		<header><h1 className="text-2xl font-semibold">Delay analysis</h1>
			<p className="text-sm text-muted">Uses the same deterministic classification as AI support.</p></header>
		<label className="flex w-64 flex-col gap-1.5 text-sm">Primary reason
			<select className="rounded-lg border border-border bg-surface p-2" value={reason}
				onChange={event => { setReason(event.target.value); setPage(0); }}>
				<option value="">All reasons</option>
				{DELAY_REASONS.map(value => <option key={value} value={value}>{statusLabel(value)}</option>)}
			</select></label>
		<QueryFeedback pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} />
		{query.data && !query.isError && <>
			{query.data.orders.length === 0 ? <p className="text-muted">No delayed orders match this filter.</p>
				: <div className="overflow-x-auto rounded-xl border border-border bg-surface">
					<table className="w-full text-left text-sm">
						<caption className="sr-only">Delayed orders</caption>
						<thead className="bg-elevated"><tr>
							{["Order", "Status", "Primary reason", "Delay", "Rider", "Evaluated"].map(label =>
								<th key={label} className="whitespace-nowrap px-4 py-3 font-medium">{label}</th>)}
						</tr></thead>
						<tbody>{query.data.orders.map(order => <tr key={order.order_id} className="border-t border-border">
							<td className="break-all px-4 py-3">{order.order_id}</td>
							<td className="px-4 py-3">{statusLabel(order.status)}</td>
							<td className="px-4 py-3">{order.primary_reason}</td>
							<td className="px-4 py-3">{order.delay_minutes === null ? "Not available" : `${order.delay_minutes} min`}</td>
							<td className="break-all px-4 py-3">{order.rider_id ?? "None"}</td>
							<td className="whitespace-nowrap px-4 py-3">{new Date(order.evaluated_at).toLocaleString()}</td>
						</tr>)}</tbody>
					</table>
				</div>}
			<Pagination page={query.data.page} pages={query.data.total_pages} total={query.data.total_elements}
				pending={query.isFetching} onPage={setPage} />
		</>}
	</div>;
}
