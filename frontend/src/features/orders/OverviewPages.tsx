import { Link } from "react-router-dom";
import { Card } from "../../shared/components/ui";
import { QueryFeedback } from "../../shared/components/QueryFeedback";
import { useOrders } from "./orderApi";
import { OrderTable } from "./OrderTable";

export function CustomerOverviewPage() {
	const query = useOrders();
	return <div className="space-y-5">
		<header><h1 className="text-2xl font-semibold">Customer overview</h1>
			<p className="text-sm text-muted">Your latest orders and next steps.</p></header>
		<Link className="font-medium text-accent underline" to="/customer/restaurants">Browse restaurants</Link>
		<QueryFeedback pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} />
		{query.data && !query.isError && <>
			<Card title="Recent activity">
				<p className="text-sm text-muted">{query.data.orders.filter(order =>
					order.status !== "DELIVERED" && order.status !== "CANCELLED").length} active orders on this loaded page
					{" · "}{query.data.total_elements} orders in your history</p>
			</Card>
			<OrderTable orders={query.data.orders} basePath="/customer/orders" />
			<Link className="text-sm text-accent underline" to="/customer/orders">View full order history</Link>
		</>}
	</div>;
}

export function RestaurantOverviewPage() {
	const query = useOrders();
	return <div className="space-y-5">
		<header><h1 className="text-2xl font-semibold">Restaurant overview</h1>
			<p className="text-sm text-muted">Recent orders for your restaurant. Counts below cover the loaded page only.</p></header>
		<QueryFeedback pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} />
		{query.data && !query.isError && <>
			<div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
				{[["Incoming", "PLACED"], ["Preparing", "ACCEPTED"], ["Ready", "READY"], ["Completed", "DELIVERED"]]
					.map(([label, status]) => <Card key={status} title={label}>
						<p className="text-2xl font-semibold">{query.data.orders.filter(order => order.status === status).length}</p>
						<p className="text-xs text-muted">On this loaded page</p>
					</Card>)}
			</div>
			<OrderTable orders={query.data.orders} basePath="/restaurant/orders" />
		</>}
		<Link className="font-medium text-accent underline" to="/restaurant/orders">Manage restaurant orders</Link>
	</div>;
}
