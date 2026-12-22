import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import type { ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router-dom";
import { configureApi, resetApiConfiguration } from "../../shared/api/client";
import { loginRequest } from "./authApi";
import type { AuthUser, Role } from "./types";

interface AuthContextValue {
	user: AuthUser | null;
	token: string | null;
	isAuthenticated: boolean;
	login: (email: string, password: string) => Promise<Role>;
	logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

/**
 * Authentication lives in memory only (FRONTEND.md 9.1/9.3): a page reload
 * intentionally signs the user out rather than leaving a token in storage.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
	const [session, setSession] = useState<{ token: string; user: AuthUser } | null>(null);
	const queryClient = useQueryClient();
	const navigate = useNavigate();
	const navigateRef = useRef(navigate);
	const sessionRef = useRef(session);

	// Keep the API bridge registered while React Router changes navigate on route transitions.
	useEffect(() => {
		navigateRef.current = navigate;
	}, [navigate]);

	const logout = useCallback(() => {
		sessionRef.current = null;
		setSession(null);
		queryClient.clear();
	}, [queryClient]);

	const login = useCallback(async (email: string, password: string): Promise<Role> => {
		const response = await loginRequest(email, password);
		const user: AuthUser = {
			id: response.user.id,
			actorId: response.user.actor_id,
			displayName: response.user.display_name,
			role: response.user.role
		};
		// A new identity must never inherit another session's cached data.
		queryClient.clear();
		const nextSession = { token: response.access_token, user };
		sessionRef.current = nextSession;
		setSession(nextSession);
		return user.role;
	}, [queryClient]);

	useEffect(() => {
		configureApi({
			getToken: () => sessionRef.current?.token ?? null,
			onUnauthorized: () => {
				logout();
				navigateRef.current("/login", { replace: true });
			}
		});
		return () => resetApiConfiguration();
	}, [logout]);

	const value = useMemo<AuthContextValue>(() => ({
		user: session?.user ?? null,
		token: session?.token ?? null,
		isAuthenticated: session !== null,
		login,
		logout
	}), [session, login, logout]);

	return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
	const context = useContext(AuthContext);
	if (context === null) {
		throw new Error("useAuth must be used within AuthProvider");
	}
	return context;
}
