import { Moon, Sun } from "lucide-react";
import { useTheme } from "../theme/ThemeContext";

export function ThemeToggle() {
	const { theme, toggleTheme } = useTheme();
	const next = theme === "light" ? "dark" : "light";
	return (
		<button
			type="button"
			onClick={toggleTheme}
			aria-label={`Switch to ${next} theme`}
			title={`Switch to ${next} theme`}
			className="rounded-lg border border-border bg-surface p-2 text-muted transition hover:text-ink"
		>
			{theme === "light" ? <Moon size={16} /> : <Sun size={16} />}
		</button>
	);
}
