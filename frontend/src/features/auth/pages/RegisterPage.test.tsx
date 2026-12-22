import { describe, expect, it, vi } from "vitest";
import userEvent from "@testing-library/user-event";
import { screen } from "@testing-library/react";
import { AppRoutes } from "../../../app/router";
import { RegisterPage } from "./RegisterPage";
import { jsonResponse, renderAt } from "../../../test/helpers";

describe("RegisterPage", () => {
	it("validates the customer registration fields locally", async () => {
		const fetchMock = vi.fn();
		vi.stubGlobal("fetch", fetchMock);
		renderAt(<RegisterPage />, "/register");

		await userEvent.type(screen.getByLabelText("Email"), "not-an-email");
		await userEvent.click(screen.getByRole("button", { name: "Create account" }));

		expect(screen.getByText("Display name must be at least 2 characters.")).toBeInTheDocument();
		expect(screen.getByText("Enter a valid email address.")).toBeInTheDocument();
		expect(screen.getByText("Password must be at least 12 characters.")).toBeInTheDocument();
		expect(fetchMock).not.toHaveBeenCalled();
	});

	it("registers a customer and returns to sign in", async () => {
		const fetchMock = vi.fn(async () => jsonResponse({
			user_id: "user-id", customer_id: "customer-id", email: "new@example.com",
			display_name: "New Customer", role: "CUSTOMER"
		}));
		vi.stubGlobal("fetch", fetchMock);
		renderAt(<AppRoutes />, "/register");

		await userEvent.type(screen.getByLabelText("Display name"), "New Customer");
		await userEvent.type(screen.getByLabelText("Email"), "new@example.com");
		await userEvent.type(screen.getByLabelText("Password"), "a-long-password-123");
		await userEvent.click(screen.getByRole("button", { name: "Create account" }));

		expect(await screen.findByRole("heading", { name: "Sign in to Acciora" })).toBeInTheDocument();
		expect(screen.getByText("Account created. Sign in to continue.")).toBeInTheDocument();
		const [url, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
		expect(url).toBe("/api/auth/register");
		expect(JSON.parse(String(init.body))).toEqual({
			email: "new@example.com", password: "a-long-password-123",
			display_name: "New Customer", role: "CUSTOMER"
		});
	});

	it("reports an existing email without exposing server internals", async () => {
		vi.stubGlobal("fetch", vi.fn(async () => jsonResponse({
			code: "EMAIL_ALREADY_EXISTS", message: "The email is already registered."
		}, 409)));
		renderAt(<RegisterPage />, "/register");

		await userEvent.type(screen.getByLabelText("Display name"), "Existing");
		await userEvent.type(screen.getByLabelText("Email"), "existing@example.com");
		await userEvent.type(screen.getByLabelText("Password"), "a-long-password-123");
		await userEvent.click(screen.getByRole("button", { name: "Create account" }));

		expect(await screen.findByRole("alert")).toHaveTextContent(
			"An account with this email already exists.");
	});
});
