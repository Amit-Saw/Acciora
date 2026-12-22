import type { ReactElement } from "react";
import { render } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { Providers } from "../app/providers";

export function renderAt(ui: ReactElement, path = "/") {
	return render(
		<MemoryRouter initialEntries={[path]}>
			<Providers>{ui}</Providers>
		</MemoryRouter>
	);
}

export function jsonResponse(body: unknown, status = 200): Response {
	return {
		ok: status >= 200 && status < 300,
		status,
		json: async () => body
	} as Response;
}

export function loginBody(role = "CUSTOMER") {
	return {
		access_token: "signed-token",
		token_type: "Bearer",
		expires_in: 1800,
		user: {
			id: "user-id",
			actor_id: "actor-id",
			display_name: "Test User",
			role
		}
	};
}
