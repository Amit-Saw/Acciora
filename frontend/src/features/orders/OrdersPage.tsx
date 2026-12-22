import { useState } from "react";
import { useAuth } from "../auth/AuthContext";
import { Button } from "../../shared/components/ui";
import { Pagination, QueryFeedback } from "../../shared/components/QueryFeedback";
import { OrderTable } from "./OrderTable";
import { useOrders } from "./orderApi";
import { ORDER_STATUSES, statusLabel } from "./types";

export function OrdersPage() {
	const { user } = useAuth();
	const [page, setPage] = useState(0);
	const [status, setStatus] = useState("");
	const query = useOrders(page, status);
	const restaurant = user?.role === "RESTAURANT";
	return <div className="space-y-5">
		<header><h1 className="text-2xl font-semibold">{restaurant ? "Restaurant orders" : "Order history"}</h1>
			<p className="text-sm text-muted">{restaurant ? "Orders belonging to your restaurant." : "Your orders, scoped by the backend."}</p></header>
		<div className="flex flex-wrap items-end gap-3">
			<label className="flex flex-col gap-1.5 text-sm">Order status
				<select className="rounded-lg border border-border bg-surface p-2" value={status}
					onChange={event => { setStatus(event.target.value); setPage(0); }}>
					<option value="">All statuses</option>
					{ORDER_STATUSES.map(value => <option key={value} value={value}>{statusLabel(value)}</option>)}
				</select>
			</label>
			<Button variant="secondary" disabled={query.isFetching} onClick={() => { void query.refetch(); }}>Refresh orders</Button>
		</div>
		<QueryFeedback pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} />
		{query.data && !query.isError && <>
			<OrderTable orders={query.data.orders} basePath={restaurant ? "/restaurant/orders" : "/customer/orders"} />
			<Pagination page={query.data.page} pages={query.data.total_pages} total={query.data.total_elements}
				pending={query.isFetching} onPage={setPage} />
		</>}
	</div>;
}
