import { LogOut } from "lucide-react";
import { NavLink, Outlet, useNavigate } from "react-router-dom";
import { useAuth } from "../../features/auth/AuthContext";
import { navigationFor, ROLE_LABEL } from "../../features/auth/roles";
import { ConnectionIndicator } from "../components/ConnectionIndicator";
import { ThemeToggle } from "../components/ThemeToggle";
import { Button } from "../components/ui";

export function AppLayout() {
	const { user, logout } = useAuth();
	const navigate = useNavigate();
	if (user === null) {
		return null;
	}
	const navigation = navigationFor(user.role);

	const signOut = () => {
		logout();
		navigate("/login", { replace: true });
	};

	return (
		<div className="flex min-h-full flex-col bg-background text-ink">
			<header className="flex items-center justify-between gap-3 border-b border-border bg-surface px-4 py-3">
				<span className="text-lg font-semibold tracking-tight">Acciora</span>
				<div className="flex items-center gap-3">
					<ConnectionIndicator />
					<ThemeToggle />
					<div className="hidden text-right sm:block">
						<p className="text-sm font-medium leading-tight">{user.displayName}</p>
						<p className="text-xs text-muted">{ROLE_LABEL[user.role]}</p>
					</div>
				</div>
			</header>
			<div className="flex flex-1 flex-col md:flex-row">
				<nav aria-label="Main navigation"
					className="flex gap-1 overflow-x-auto border-b border-border bg-surface p-2 md:w-56 md:flex-col md:border-b-0 md:border-r">
					{navigation.map(item => (
						<NavLink
							key={item.to}
							to={item.to}
							end
							className={({ isActive }) => `rounded-lg px-3 py-2 text-sm transition ${isActive ? "bg-elevated font-medium text-ink" : "text-muted hover:text-ink"}`}
						>
							{item.label}
						</NavLink>
					))}
					<Button variant="secondary" onClick={signOut}
						className="md:mt-auto">
						<LogOut size={15} /> Logout
					</Button>
				</nav>
				<main className="flex-1 p-4 md:p-8">
					<Outlet />
				</main>
			</div>
		</div>
	);
}
