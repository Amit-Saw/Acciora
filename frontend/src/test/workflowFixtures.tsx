import { Link } from "react-router-dom";
import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useAuth } from "../features/auth/AuthContext";
import { AppRoutes } from "../app/router";
import { renderAt } from "./helpers";

export const restaurantFixture = {
	id: "restaurant-1", name: "Garden Kitchen", lat: 21.1458, lng: 79.0882,
	address: "Market Road", accepting_orders: true
};

export const orderFixture = {
	id: "order-1", customer_id: "customer-1", restaurant_id: "restaurant-1",
	status: "PLACED", payment_status: "PENDING", total: 125.50, currency: "INR",
	pickup: { lat: 21.1458, lng: 79.0882 },
	delivery: { lat: 21.15, lng: 79.09, address: "Library Road" },
	created_at: "2026-12-22T10:00:00Z", updated_at: "2026-12-22T10:00:00Z",
	accepted_at: null, ready_at: null, picked_up_at: null, delivered_at: null, cancelled_at: null
};

export function pageOf(orders: unknown[], page = 0, total = orders.length) {
	return { orders, page, size: 20, total_elements: total, total_pages: Math.ceil(total / 20) };
}

function TestSession({ path }: { path: string }) {
	const { login, user } = useAuth();
	return <aside aria-label="Test session">
		<button onClick={() => { void login("test@example.com", "test-password"); }}>Start test session</button>
		{user && <Link to={path}>Open workflow</Link>}
	</aside>;
}

export async function openWorkflow(path: string) {
	renderAt(<><TestSession path={path} /><AppRoutes /></>, "/login");
	await userEvent.click(screen.getByRole("button", { name: "Start test session" }));
	await userEvent.click(await screen.findByRole("link", { name: "Open workflow" }));
}
