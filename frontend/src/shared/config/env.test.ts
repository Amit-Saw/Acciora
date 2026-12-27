import { afterEach, describe, expect, it, vi } from "vitest";

afterEach(() => {
	vi.unstubAllEnvs();
	vi.resetModules();
});

describe("API base URL", () => {
	it("removes trailing slashes from the configured backend URL", async () => {
		vi.stubEnv("VITE_API_BASE_URL", "https://api.example.test///");
		const { API_BASE_URL } = await import("./env");
		expect(API_BASE_URL).toBe("https://api.example.test");
	});

	it("keeps same-origin requests when no backend URL is configured", async () => {
		vi.stubEnv("VITE_API_BASE_URL", "");
		const { API_BASE_URL } = await import("./env");
		expect(API_BASE_URL).toBe("");
	});
});
