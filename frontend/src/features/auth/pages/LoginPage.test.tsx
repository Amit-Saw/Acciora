import { describe, expect, it, vi } from "vitest";
import userEvent from "@testing-library/user-event";
import { screen } from "@testing-library/react";
import { AppRoutes } from "../../../app/router";
import { LoginPage } from "./LoginPage";
import { jsonResponse, loginBody, renderAt } from "../../../test/helpers";

describe("LoginPage", () => {
	it("validates required inputs without calling the API", async () => {
		const fetchMock = vi.fn();
		vi.stubGlobal("fetch", fetchMock);
		renderAt(<LoginPage />, "/login");

		await userEvent.click(screen.getByRole("button", { name: "Sign in" }));

		expect(screen.getByText("Email is required.")).toBeInTheDocument();
		expect(screen.getByText("Password is required.")).toBeInTheDocument();
		expect(fetchMock).not.toHaveBeenCalled();
	});

	it("authenticates with real credentials and redirects by role", async () => {
		const fetchMock = vi.fn(async () => jsonResponse(loginBody("RIDER")));
		vi.stubGlobal("fetch", fetchMock);
		renderAt(<AppRoutes />, "/login");

		await userEvent.type(screen.getByLabelText("Email"), "rider@example.com");
		await userEvent.type(screen.getByLabelText("Password"), "secret-password");
		await userEvent.click(screen.getByRole("button", { name: "Sign in" }));

		expect(await screen.findByRole("heading", { name: "Rider overview" })).toBeInTheDocument();
		const [url, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
		expect(url).toBe("/api/auth/login");
		expect(JSON.parse(String(init.body))).toEqual({ email: "rider@example.com", password: "secret-password" });
	});

	it("shows a generic error for rejected credentials", async () => {
		vi.stubGlobal("fetch", vi.fn(async () => jsonResponse({
			code: "INVALID_CREDENTIALS", message: "Invalid credentials"
		}, 401)));
		renderAt(<LoginPage />, "/login");

		await userEvent.type(screen.getByLabelText("Email"), "nobody@example.com");
		await userEvent.type(screen.getByLabelText("Password"), "wrong-password");
		await userEvent.click(screen.getByRole("button", { name: "Sign in" }));

		expect(await screen.findByRole("alert")).toHaveTextContent("Email or password is incorrect.");
		expect(screen.queryByText("Invalid credentials")).not.toBeInTheDocument();
	});

	it("prevents duplicate submissions while a request is in flight", async () => {
		let resolveRequest: ((response: Response) => void) | undefined;
		const fetchMock = vi.fn(() => new Promise<Response>(resolve => {
			resolveRequest = resolve;
		}));
		vi.stubGlobal("fetch", fetchMock);
		renderAt(<LoginPage />, "/login");

		await userEvent.type(screen.getByLabelText("Email"), "person@example.com");
		await userEvent.type(screen.getByLabelText("Password"), "secret-password");
		await userEvent.click(screen.getByRole("button", { name: "Sign in" }));

		expect(screen.getByRole("button", { name: "Signing in..." })).toBeDisabled();
		await userEvent.click(screen.getByRole("button", { name: "Signing in..." }));
		expect(fetchMock).toHaveBeenCalledTimes(1);
		resolveRequest?.(jsonResponse(loginBody()));
	});
});
