import { test, expect } from "@playwright/test";
import type { Page } from "@playwright/test";

/**
 * Customer acceptance against the selected SPA and backend:
 * public customer registration, login, authenticated discovery, role guard,
 * responsive overflow and both theme directions.
 */
test("customer workflow stays authenticated and usable", async ({ page }) => {
	const email = `e2e-${Date.now()}-${Math.random().toString(36).slice(2, 8)}@example.invalid`;
	const password = "A-strong-passw0rd!";
	const pageErrors: string[] = [];
	page.on("pageerror", error => pageErrors.push(error.message));

	await page.goto("/register");
	await page.getByLabel("Display name").fill("Mobile Acceptance");
	await page.getByLabel("Email").fill(email);
	await page.getByLabel("Password").fill(password);
	const registered = page.waitForResponse(response => response.url().includes("/api/auth/register"));
	await page.getByRole("button", { name: "Create account" }).click();
	expect((await registered).status()).toBe(201);
	await expect(page.getByRole("heading", { name: "Sign in to Acciora" })).toBeVisible();

	await page.getByLabel("Email").fill(email);
	await page.getByLabel("Password").fill(password);
	await page.getByRole("button", { name: "Sign in" }).click();
	await expect(page.getByRole("heading", { name: "Customer overview" })).toBeVisible();

	await page.getByRole("navigation", { name: "Main navigation" })
			.getByRole("link", { name: "Restaurants", exact: true }).click();
	await expect(page.getByRole("heading", { name: "Restaurants" })).toBeVisible();
	await expect(page.getByRole("link", { name: "Create order" }).first()).toBeVisible();
	expect(await horizontalOverflow(page)).toBeLessThanOrEqual(1);
	expect(await visibleLinks(page)).toBeGreaterThan(0);

	const toggle = page.getByRole("button", { name: /Switch to (light|dark) theme/ });
	const initial = await theme(page);
	await toggle.click();
	expect(await theme(page)).not.toBe(initial);
	await toggle.click();
	expect(await theme(page)).toBe(initial);

	// In-app navigation keeps the session, so the role guard (not login) handles the route.
	await page.evaluate(() => {
		window.history.pushState({}, "", "/admin");
		window.dispatchEvent(new PopStateEvent("popstate"));
	});
	await expect(page.getByRole("heading", { name: "Insufficient permission" })).toBeVisible();

	// A reload intentionally drops the in-memory session; protected content never appears.
	await page.goto("/admin");
	await expect(page.getByRole("heading", { name: "Sign in to Acciora" })).toBeVisible();

	expect(pageErrors).toEqual([]);
});

async function theme(page: Page): Promise<string | undefined> {
	return page.evaluate(() => document.documentElement.dataset.theme);
}

async function horizontalOverflow(page: Page): Promise<number> {
	return page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
}

async function visibleLinks(page: Page): Promise<number> {
	return page.locator("nav a:visible").count();
}
