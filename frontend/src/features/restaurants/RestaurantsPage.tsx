import { useState } from "react";
import { Link } from "react-router-dom";
import { Pagination, QueryFeedback } from "../../shared/components/QueryFeedback";
import { Button, Card, Field } from "../../shared/components/ui";
import { useRestaurants } from "./restaurantApi";

export function RestaurantsPage() {
	const [page, setPage] = useState(0);
	const [search, setSearch] = useState("");
	const [draft, setDraft] = useState("");
	const [accepting, setAccepting] = useState(true);
	const query = useRestaurants(page, search, accepting);
	return <div className="space-y-5">
		<header><h1 className="text-2xl font-semibold">Restaurants</h1>
			<p className="text-sm text-muted">Choose a kitchen for demonstration order entry.</p></header>
		<form className="flex flex-wrap items-end gap-3" onSubmit={event => {
			event.preventDefault(); setPage(0); setSearch(draft.trim());
		}}>
			<Field id="restaurant-search" label="Restaurant name" value={draft} maxLength={160}
				onChange={event => setDraft(event.target.value)} />
			<label className="flex flex-col gap-1.5 text-sm">Availability
				<select className="rounded-lg border border-border bg-surface p-2" value={String(accepting)}
					onChange={event => { setAccepting(event.target.value === "true"); setPage(0); }}>
					<option value="true">Accepting orders</option><option value="false">Not accepting orders</option>
				</select>
			</label>
			<Button type="submit">Search</Button>
		</form>
		<QueryFeedback pending={query.isPending} error={query.error} retry={() => { void query.refetch(); }} />
		{query.data && !query.isError && <>
			{query.data.restaurants.length === 0 && <p className="text-muted">No restaurants match these filters.</p>}
			<div className="grid gap-4 lg:grid-cols-2">
				{query.data.restaurants.map(restaurant => <Card key={restaurant.id} title={restaurant.name}>
					<p className="text-sm text-muted">{restaurant.address ?? `${restaurant.lat}, ${restaurant.lng}`}</p>
					<p className="my-3 text-sm">{restaurant.accepting_orders ? "Accepting orders" : "Not accepting orders"}</p>
					{restaurant.accepting_orders && <Link className="font-medium text-accent underline"
						to={`/customer/orders/new?restaurant=${encodeURIComponent(restaurant.id)}`}>Create order</Link>}
				</Card>)}
			</div>
			<Pagination page={query.data.page} pages={query.data.total_pages} total={query.data.total_elements}
				pending={query.isFetching} onPage={setPage} />
		</>}
	</div>;
}
