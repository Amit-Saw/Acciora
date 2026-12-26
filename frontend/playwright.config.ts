import { defineConfig, devices } from "@playwright/test";

/**
 * Deployed acceptance testing. Kept out of the Vitest pattern (`*.e2e.ts`)
 * so unit tests never try to execute browser suites.
 */
export default defineConfig({
	testDir: "./e2e",
	testMatch: "**/*.e2e.ts",
	timeout: 180_000,
	expect: { timeout: 20_000 },
	fullyParallel: false,
	workers: 1,
	reporter: [["list"]],
	use: {
		baseURL: process.env.E2E_BASE_URL ?? "https://acciora.vercel.app",
		trace: "retain-on-failure"
	},
	projects: [
		{ name: "mobile-chromium", use: { ...devices["Pixel 5"] } },
		...(process.env.E2E_BASE_URL
			? [{ name: "desktop-chromium", use: { ...devices["Desktop Chrome"] } }]
			: [])
	]
});
