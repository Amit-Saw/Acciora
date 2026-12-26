import { test, expect } from "@playwright/test";
import type { Page } from "@playwright/test";

// These tests use real server-issued evaluation tokens, not password login.
// They must never provision actors on a shared or deployed backend.
const baseURL = process.env.E2E_BASE_URL ?? "";
const apiURL = process.env.E2E_EVAL_API_URL ?? "";
const isolated = /^http:\/\/(127\.0\.0\.1|localhost):\d+$/.test(baseURL)
	&& /^http:\/\/(127\.0\.0\.1|localhost):\d+$/.test(apiURL);

test.use({ trace: "off" }); // Trace archives could otherwise persist bearer tokens.
test.skip(!isolated, "Requires explicit loopback frontend and isolated evaluation backend");

type Role = "RESTAURANT" | "RIDER" | "ADMIN";

function claims(token: string): { sub: string; role: Role; actor_id: string } {
	return JSON.parse(Buffer.from(token.split(".")[1], "base64url").toString());
}

async function enterWithToken(page: Page, actorId: string, token: string, expectedRole: Role) {
	const identity = claims(token);
	expect(identity.role).toBe(expectedRole);
	expect(identity.actor_id).toBe(actorId);
	await page.route("**/api/auth/login", route => route.fulfill({
		status: 200,
		contentType: "application/json",
		body: JSON.stringify({
			access_token: token,
			token_type: "Bearer",
			expires_in: 3600,
			user: {
				id: identity.sub,
				actor_id: actorId,
				display_name: `Isolated ${expectedRole.toLowerCase()}`,
				role: expectedRole
			}
		})
	}));
	await page.goto("/login");
	await page.getByLabel("Email").fill("eval@example.invalid");
	await page.getByLabel("Password").fill("not-a-password-login");
	await page.getByRole("button", { name: "Sign in" }).click();
}

async function checkThemeAndLayout(page: Page) {
	const before = await page.evaluate(() => document.documentElement.dataset.theme);
	await page.getByRole("button", { name: /Switch to (light|dark) theme/ }).click();
	expect(await page.evaluate(() => document.documentElement.dataset.theme)).not.toBe(before);
	await page.getByRole("button", { name: /Switch to (light|dark) theme/ }).click();
	expect(await page.evaluate(() => document.documentElement.dataset.theme)).toBe(before);
	expect(await page.evaluate(() =>
		document.documentElement.scrollWidth - document.documentElement.clientWidth)).toBeLessThanOrEqual(1);
}

test("restaurant workflow uses an authorized evaluation token", async ({ page, request }) => {
	const response = await request.post(`${apiURL}/api/eval/actors`, {
		data: { riders: 0, restaurants: 1, customers: 0, rider_capacity: 1,
			near: { lat: 21.1458, lng: 79.0882 } }
	});
	expect(response.ok()).toBe(true);
	const { restaurants } = await response.json();
	await enterWithToken(page, restaurants[0].id, restaurants[0].token, "RESTAURANT");
	await expect(page.getByRole("heading", { name: "Restaurant overview" })).toBeVisible();
	await expect(page.getByRole("link", { name: "Manage restaurant orders" })).toBeVisible();
	await expect(page.getByText("No orders match these filters.")).toBeVisible();
	await page.getByRole("link", { name: "Manage restaurant orders" }).click();
	await expect(page.getByRole("heading", { name: "Restaurant orders" })).toBeVisible();
	await expect(page.getByText("No orders match these filters.")).toBeVisible();
	await checkThemeAndLayout(page);
});

test("rider workflow uses an authorized evaluation token", async ({ page, request }) => {
	const response = await request.post(`${apiURL}/api/eval/actors`, {
		data: { riders: 1, restaurants: 0, customers: 0, rider_capacity: 2,
			near: { lat: 21.1458, lng: 79.0882 } }
	});
	expect(response.ok()).toBe(true);
	const { riders } = await response.json();
	await enterWithToken(page, riders[0].id, riders[0].token, "RIDER");
	await expect(page.getByRole("heading", { name: "Rider dashboard" })).toBeVisible();
	await expect(page.getByRole("button", { name: "Go unavailable" })).toBeVisible();
	await expect(page.getByText("0 actionable offers")).toBeVisible();
	await page.getByRole("button", { name: "Go unavailable" }).click();
	await expect(page.getByRole("button", { name: "Go available" })).toBeVisible();
	await page.getByRole("button", { name: "Go available" }).click();
	await expect(page.getByRole("button", { name: "Go unavailable" })).toBeVisible();
	await page.getByRole("button", { name: "Share simulated location" }).click();
	await expect(page.getByRole("status").filter({ hasText: "Sharing simulated location" })).toContainText("Last sent");
	await page.getByRole("button", { name: "Stop sharing" }).click();
	await expect(page.getByRole("link", { name: "Open offers" })).toBeVisible();
	await checkThemeAndLayout(page);
});

test("admin workflow requires an owner-provided authorized token", async ({ page }) => {
	const token = process.env.E2E_ADMIN_TOKEN;
	test.skip(!token, "No authorized admin token supplied");
	const identity = claims(token!);
	await enterWithToken(page, identity.actor_id, token!, "ADMIN");
	await expect(page.getByRole("heading", { name: "Operational overview" })).toBeVisible();
	await expect(page.getByRole("heading", { name: "Orders", exact: true })).toBeVisible();
	await checkThemeAndLayout(page);
});
