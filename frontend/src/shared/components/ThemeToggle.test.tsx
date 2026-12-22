import { describe, expect, it } from "vitest";
import userEvent from "@testing-library/user-event";
import { screen } from "@testing-library/react";
import { renderAt } from "../../test/helpers";
import { ThemeToggle } from "./ThemeToggle";

describe("ThemeToggle", () => {
	it("switches between light and dark themes and persists the choice", async () => {
		renderAt(<ThemeToggle />);

		expect(document.documentElement.dataset.theme).toBe("light");
		await userEvent.click(screen.getByRole("button", { name: "Switch to dark theme" }));

		expect(document.documentElement.dataset.theme).toBe("dark");
		expect(window.localStorage.getItem("acciora.theme")).toBe("dark");
		await userEvent.click(screen.getByRole("button", { name: "Switch to light theme" }));
		expect(document.documentElement.dataset.theme).toBe("light");
	});
});
