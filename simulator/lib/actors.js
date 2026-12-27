/**
 * Provisions actors through the evaluation endpoint. The simulator never writes
 * application state directly; the endpoint persists real users and profiles and
 * returns ordinary JWTs.
 */
export async function provisionActors(api, config) {
	const { body } = await api.post("generateActors", "/api/eval/actors", {
		timeoutMs: config.actorRequestTimeoutMs,
		body: {
			riders: config.riders,
			restaurants: config.restaurants,
			customers: config.customers,
			near: { lat: config.nearLat, lng: config.nearLng },
			rider_capacity: config.riderCapacity
		}
	});
	for (const field of ["riders", "restaurants", "customers"]) {
		if (!Array.isArray(body?.[field])) {
			throw new Error(`Evaluation response is missing the "${field}" array; is EVAL_ENABLED=true?`);
		}
	}
	if (body.riders.length !== config.riders || body.restaurants.length !== config.restaurants
		|| body.customers.length !== config.customers) {
		throw new Error("Evaluation endpoint returned a different actor count than requested");
	}
	return {
		riders: body.riders.map(rider => ({ id: rider.id, token: rider.token, capacity: rider.capacity })),
		restaurants: body.restaurants.map(restaurant => ({ id: restaurant.id, token: restaurant.token })),
		customers: body.customers.map(customer => ({ id: customer.id, token: customer.token }))
	};
}
