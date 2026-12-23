import test from "node:test";
import assert from "node:assert/strict";
import { Simulation } from "../lib/workflow.js";

function simulation(api) {
	return new Simulation({
		api,
		config: {
			pollIntervalMs: 1,
			completeDeliveries: false,
			timeoutSeconds: 1,
			prepDelayMs: 0,
			locationIntervalMs: 1000,
			seed: 1,
			ignoreOfferRatio: 0,
			offlineRiderRatio: 0
		},
		actors: { riders: [{ id: "rider-1", token: "t", capacity: 2 }], restaurants: [], customers: [] },
		metrics: { record() {} }
	});
}

test("offers from earlier runs do not consume rider capacity", async () => {
	let accepts = 0;
	const api = {
		async get() { return { body: { offers: [{ offer_id: "offer-1", order_id: "unknown-order" }] } }; },
		async post() { accepts++; return { body: {} }; }
	};
	const sim = simulation(api);
	const rider = [...sim.riders.values()][0];

	await sim.pollOffers(rider);

	assert.equal(accepts, 0);
	assert.equal(rider.active, 0);
	assert.equal(sim.offers.stale, 1);
});

test("offers for this run's orders are accepted and tracked", async () => {
	let accepts = 0;
	const api = {
		async get() { return { body: { offers: [{ offer_id: "offer-2", order_id: "order-1" }] } }; },
		async post() {
			accepts++;
			return { body: { assignment_id: "assignment-1", active_assignments: 1, capacity: 2 } };
		}
	};
	const sim = simulation(api);
	const rider = [...sim.riders.values()][0];
	const order = { assigned: false, assignmentIds: new Set() };
	sim.orders.set("order-1", order);

	await sim.pollOffers(rider);

	assert.equal(accepts, 1);
	assert.equal(rider.active, 1);
	assert.equal(order.assigned, true);
	assert.equal(sim.assignedCount, 1);
	assert.equal(sim.offers.stale, 0);
});
