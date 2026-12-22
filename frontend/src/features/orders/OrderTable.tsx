import { Link } from "react-router-dom";
import type { Order } from "./types";
import { statusLabel } from "./types";

export function money(order: Pick<Order, "total" | "currency">): string {
	return new Intl.NumberFormat("en-IN", { style: "currency", currency: order.currency }).format(order.total);
}

export function OrderTable({ orders, basePath, linkToDetails = true }:
	{ orders: Order[]; basePath?: string; linkToDetails?: boolean }) {
	if (orders.length === 0) return <p className="py-6 text-sm text-muted">No orders match these filters.</p>;
	return <div className="overflow-x-auto rounded-xl border border-border bg-surface">
		<table className="w-full text-left text-sm">
			<caption className="sr-only">Orders</caption>
			<thead className="bg-elevated"><tr>
				{["Order", "Restaurant", "Total", "Payment", "Status", "Created"].map(label =>
					<th key={label} className="whitespace-nowrap px-4 py-3 font-medium">{label}</th>)}
			</tr></thead>
			<tbody>{orders.map(order => <tr key={order.id} className="border-t border-border">
				<td className="px-4 py-3">{linkToDetails && basePath
					? <Link className="font-medium text-accent underline"
						to={`${basePath}/${encodeURIComponent(order.id)}`}>{order.id}</Link>
					: <span className="break-all">{order.id}</span>}</td>
				<td className="px-4 py-3">{order.restaurant_id}</td>
				<td className="whitespace-nowrap px-4 py-3">{money(order)}</td>
				<td className="px-4 py-3">{statusLabel(order.payment_status)}</td>
				<td className="whitespace-nowrap px-4 py-3">{statusLabel(order.status)}</td>
				<td className="whitespace-nowrap px-4 py-3">{new Date(order.created_at).toLocaleString()}</td>
			</tr>)}</tbody>
		</table>
	</div>;
}
