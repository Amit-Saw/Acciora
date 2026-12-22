import { describe, expect, it, vi } from "vitest";
import { apiRequest, ApiError, configureApi, resetApiConfiguration } from "./client";

describe("apiRequest", () => {
	it("attaches the in-memory token and parses JSON", async () => {
		configureApi({ getToken: () => "token-123", onUnauthorized: vi.fn() });
		const fetchMock = vi.fn(async () => ({
			ok: true, status: 200, json: async () => ({ value: 1 })
		} as Response));
		vi.stubGlobal("fetch", fetchMock);

		await expect(apiRequest("/api/example")).resolves.toEqual({ value: 1 });
		const [, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
		expect(new Headers(init.headers).get("Authorization")).toBe("Bearer token-123");
		resetApiConfiguration();
	});

	it("signals 401 to the auth owner and exposes the error contract", async () => {
		const onUnauthorized = vi.fn();
		configureApi({ getToken: () => null, onUnauthorized });
		vi.stubGlobal("fetch", vi.fn(async () => ({
			ok: false,
			status: 401,
			json: async () => ({ code: "TOKEN_EXPIRED", message: "The token expired.", details: [] })
		} as Response)));

		const failure = apiRequest("/api/protected");
		await expect(failure).rejects.toBeInstanceOf(ApiError);
		await expect(failure).rejects.toMatchObject({
			status: 401, code: "TOKEN_EXPIRED", message: "The token expired."
		});
		expect(onUnauthorized).toHaveBeenCalledOnce();
		resetApiConfiguration();
	});

	it("handles empty successful responses", async () => {
		resetApiConfiguration();
		vi.stubGlobal("fetch", vi.fn(async () => ({
			ok: true, status: 204
		} as Response)));
		await expect(apiRequest("/api/empty")).resolves.toBeUndefined();
	});

	it("does not sign a new session out when an earlier session's request returns 401", async () => {
		let token = "old-token";
		const onUnauthorized = vi.fn();
		configureApi({ getToken: () => token, onUnauthorized });
		let finish!: (response: Response) => void;
		vi.stubGlobal("fetch", vi.fn(() => new Promise<Response>(resolve => { finish = resolve; })));
		const pending = apiRequest("/api/orders");
		token = "new-token";
		finish({ ok: false, status: 401, json: async () => ({ code: "TOKEN_EXPIRED" }) } as Response);
		await expect(pending).rejects.toMatchObject({ status: 401 });
		expect(onUnauthorized).not.toHaveBeenCalled();
		resetApiConfiguration();
	});
});
