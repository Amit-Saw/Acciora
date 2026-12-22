import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { errorMessage, QueryFeedback } from "../../shared/components/QueryFeedback";
import { Button, Card } from "../../shared/components/ui";
import { useRiderAssignments, useRiderId, updateOrderStatus } from "./riderApi";
import { invalidateRiderState } from "./RiderOffersPage";

export function RiderAssignmentsPage() {
	const riderId = useRiderId();
	const query = useRiderAssignments(riderId);
	return <div className="space-y-5">
		<header><h1 className="text-2xl font-semibold">Assignments</h1>
			<p className="text-sm text-muted">Each active assignment is managed independently.</p></header>
		<QueryFeedback pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} />
		{query.data && !query.isError && (query.data.assignments.length === 0
			? <p className="text-muted">No assignments yet.</p>
			: <ul className="space-y-3">{query.data.assignments.map(assignment =>
				<li key={assignment.id}><Card>
					<div className="flex flex-wrap items-center justify-between gap-2 text-sm">
						<Link className="break-all font-medium text-accent underline"
							to={`/rider/assignments/${assignment.id}`}>{assignment.order_id}</Link>
						<span>{assignment.status} · {assignment.order_status}</span>
					</div>
					<p className="mt-2 text-xs text-muted">Pickup {assignment.pickup.lat}, {assignment.pickup.lng}
						{" → "}delivery {assignment.delivery.lat}, {assignment.delivery.lng}</p>
				</Card></li>)}</ul>)}
	</div>;
}

export function RiderAssignmentDetailsPage() {
	const { id = "" } = useParams();
	const riderId = useRiderId();
	const cache = useQueryClient();
	const query = useRiderAssignments(riderId, 0, 100);
	const [failure, setFailure] = useState<string | null>(null);
	const assignment = query.data?.assignments.find(candidate => candidate.id === id);
	const action = useMutation({
		mutationFn: (status: "PICKED_UP" | "DELIVERED") => {
			if (!assignment) {
				throw new Error("Assignment is not loaded.");
			}
			return updateOrderStatus(assignment.order_id, status);
		},
		onSuccess: () => { setFailure(null); invalidateRiderState(cache); },
		onError: error => { setFailure(errorMessage(error)); invalidateRiderState(cache); }
	});

	return <div className="max-w-3xl space-y-5">
		<header><h1 className="text-2xl font-semibold">Delivery workflow</h1>
			<p className="break-all text-sm text-muted">{id}</p></header>
		<QueryFeedback pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} />
		{!query.isPending && !query.isError && !assignment && <p className="text-muted">Assignment not found.</p>}
		{assignment && <>
			<Card title="Assignment">
				<dl className="grid grid-cols-2 gap-2 text-sm">
					<dt className="text-muted">Order</dt><dd className="break-all">{assignment.order_id}</dd>
					<dt className="text-muted">Assignment</dt><dd>{assignment.status}</dd>
					<dt className="text-muted">Order status</dt><dd data-order-status>{assignment.order_status}</dd>
					<dt className="text-muted">Pickup</dt><dd>{assignment.pickup.lat}, {assignment.pickup.lng}</dd>
					<dt className="text-muted">Delivery</dt><dd>{assignment.delivery.lat}, {assignment.delivery.lng}</dd>
				</dl>
			</Card>
			<Card title="Actions">
				{failure && <p role="alert" className="mb-3 text-sm text-danger">{failure}</p>}
				<div className="flex flex-wrap gap-3">
					<Button disabled={action.isPending || assignment.status !== "ACTIVE"
						|| assignment.order_status !== "READY"} onClick={() => action.mutate("PICKED_UP")}>
						Confirm pickup
					</Button>
					<Button disabled={action.isPending || assignment.status !== "ACTIVE"
						|| assignment.order_status !== "PICKED_UP"} onClick={() => action.mutate("DELIVERED")}>
						Confirm delivery
					</Button>
					<Button variant="secondary" disabled={query.isFetching} onClick={() => { void query.refetch(); }}>
						Refresh
					</Button>
					{action.isPending && <span role="status" className="text-sm text-muted">Updating order…</span>}
				</div>
				<p className="mt-3 text-xs text-muted">Pickup requires a ready order; delivery requires a confirmed pickup. The backend revalidates both.</p>
			</Card>
		</>}
		<Link className="text-sm text-accent underline" to="/rider/assignments">Back to assignments</Link>
	</div>;
}
