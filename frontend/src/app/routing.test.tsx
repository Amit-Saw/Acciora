import { describe, expect, it, vi } from "vitest";
import userEvent from "@testing-library/user-event";
import { render, screen, within } from "@testing-library/react";
import { Link, Route, Routes } from "react-router-dom";
import { App } from "./App";
import { AppRoutes } from "./router";
import { LoginPage } from "../features/auth/pages/LoginPage";
import { UnauthorizedPage } from "../features/auth/pages/StatusPages";
import { ProtectedRoute } from "../shared/components/ProtectedRoute";
import { jsonResponse, loginBody, renderAt } from "../test/helpers";

async function signIn(email = "user@example.com") {
	await userEvent.type(screen.getByLabelText("Email"), email);
	await userEvent.type(screen.getByLabelText("Password"), "secret-password");
	await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
}

describe("routing and session", () => {
	it("renders the application at the default route", async () => {
		render(<App />);
		expect(await screen.findByRole("heading", { name: "Sign in to Acciora" })).toBeInTheDocument();
	});

	it("redirects unauthenticated users away from protected routes", () => {
		renderAt(<AppRoutes />, "/admin");
		expect(screen.getByRole("heading", { name: "Sign in to Acciora" })).toBeInTheDocument();
		expect(screen.queryByText("Administrator overview")).not.toBeInTheDocument();
	});

	it("shows only the authenticated role's navigation", async () => {
		vi.stubGlobal("fetch", vi.fn(async (path: string) => jsonResponse(path.startsWith("/api/orders?")
			? { orders: [], page: 0, size: 20, total_elements: 0, total_pages: 0 }
			: loginBody("RESTAURANT"))));
		renderAt(<AppRoutes />, "/login");

		await signIn();

		expect(await screen.findByRole("heading", { name: "Restaurant overview" })).toBeInTheDocument();
		const links = within(screen.getByRole("navigation", { name: "Main navigation" })).getAllByRole("link");
		expect(links).toHaveLength(2);
		expect(links[0]).toHaveTextContent("Overview");
		expect(links[0]).toHaveAttribute("href", "/restaurant");
		expect(links[1]).toHaveAttribute("href", "/restaurant/orders");
		expect(screen.getByRole("button", { name: "Logout" })).toBeInTheDocument();
	});

	it("denies a role mismatch without revealing the protected content", async () => {
		vi.stubGlobal("fetch", vi.fn(async () => jsonResponse(loginBody("RIDER"))));
		renderAt(
			<Routes>
				<Route path="/login" element={<LoginPage />} />
				<Route path="/rider" element={<Link to="/admin">Admin area</Link>} />
				<Route element={<ProtectedRoute roles={["ADMIN"]} />}>
					<Route path="/admin" element={<div>Admin secret</div>} />
				</Route>
				<Route path="/unauthorized" element={<UnauthorizedPage />} />
			</Routes>, "/login");

		await signIn();
		await userEvent.click(await screen.findByRole("link", { name: "Admin area" }));

		expect(screen.getByRole("heading", { name: "Insufficient permission" })).toBeInTheDocument();
		expect(screen.queryByText("Admin secret")).not.toBeInTheDocument();
	});

	it("logout clears the protected session state", async () => {
		vi.stubGlobal("fetch", vi.fn(async (path: string) => jsonResponse(path.startsWith("/api/orders?")
			? { orders: [], page: 0, size: 20, total_elements: 0, total_pages: 0 }
			: loginBody("CUSTOMER"))));
		renderAt(<AppRoutes />, "/login");

		await signIn();
		expect(await screen.findByRole("heading", { name: "Customer overview" })).toBeInTheDocument();
		await userEvent.click(screen.getByRole("button", { name: "Logout" }));

		expect(await screen.findByRole("heading", { name: "Sign in to Acciora" })).toBeInTheDocument();
		expect(screen.queryByText("Customer overview")).not.toBeInTheDocument();
	});

	it("applies role guards to the real application routes after sign in", async () => {
		vi.stubGlobal("fetch", vi.fn(async (path: string) => jsonResponse(path.startsWith("/api/orders?")
			? { orders: [], page: 0, size: 20, total_elements: 0, total_pages: 0 }
			: loginBody("CUSTOMER"))));
		renderAt(<><Link to="/restaurant">Restaurant area</Link><AppRoutes /></>, "/login");
		await signIn();
		await screen.findByRole("heading", { name: "Customer overview" });
		await userEvent.click(screen.getByRole("link", { name: "Restaurant area" }));
		expect(await screen.findByRole("heading", { name: "Insufficient permission" })).toBeInTheDocument();
		expect(screen.queryByRole("heading", { name: "Restaurant overview" })).not.toBeInTheDocument();
	});

	it("does not follow another role's saved destination when signing in", async () => {
		vi.stubGlobal("fetch", vi.fn(async (path: string) => jsonResponse(path.startsWith("/api/orders?")
			? { orders: [], page: 0, size: 20, total_elements: 0, total_pages: 0 }
			: loginBody("RESTAURANT"))));
		renderAt(<AppRoutes />, "/customer/orders");
		await signIn();
		expect(await screen.findByRole("heading", { name: "Restaurant overview" })).toBeInTheDocument();
		expect(screen.queryByRole("heading", { name: "Insufficient permission" })).not.toBeInTheDocument();
	});
});
