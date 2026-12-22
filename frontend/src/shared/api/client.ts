import { API_BASE_URL } from "../config/env";

export interface ApiErrorDetail {
	field?: string;
	message?: string;
}

export class ApiError extends Error {
	readonly status: number;

	readonly code: string | null;

	readonly details: ApiErrorDetail[];

	constructor(status: number, code: string | null, message: string, details: ApiErrorDetail[] = []) {
		super(message);
		this.name = "ApiError";
		this.status = status;
		this.code = code;
		this.details = details;
	}
}

type UnauthorizedHandler = () => void;

let tokenProvider: () => string | null = () => null;

let unauthorizedHandler: UnauthorizedHandler | null = null;

/**
 * The AuthContext owns identity and registers the bridge. The client never
 * reads storage, so a token cannot outlive the authentication state.
 */
export function configureApi(options: {
	getToken: () => string | null;
	onUnauthorized: () => void;
}): void {
	tokenProvider = options.getToken;
	unauthorizedHandler = options.onUnauthorized;
}

export function resetApiConfiguration(): void {
	tokenProvider = () => null;
	unauthorizedHandler = null;
}

/** Lets non-fetch transports (SSE) reuse the AuthContext's single 401 policy. */
export function notifyUnauthorized(): void {
	unauthorizedHandler?.();
}

export async function apiRequest<T>(path: string, init: RequestInit = {}): Promise<T> {
	const headers = new Headers(init.headers);
	if (init.body !== undefined) {
		headers.set("Content-Type", "application/json");
	}
	const token = tokenProvider();
	if (token) {
		headers.set("Authorization", `Bearer ${token}`);
	}

	const response = await fetch(`${API_BASE_URL}${path}`, { ...init, headers });
	// A late response from a signed-out identity must not clear a newer session.
	if (response.status === 401 && token === tokenProvider()) {
		unauthorizedHandler?.();
	}
	if (!response.ok) {
		let code: string | null = null;
		let message = `Request failed with status ${response.status}`;
		let details: ApiErrorDetail[] = [];
		try {
			const body = await response.json();
			code = body?.code ?? null;
			message = body?.message ?? message;
			details = body?.details ?? [];
		}
		catch {
			// Keep the status-based message for non-JSON failures.
		}
		throw new ApiError(response.status, code, message, details);
	}
	if (response.status === 204) {
		return undefined as T;
	}
	return (await response.json()) as T;
}

export function jsonBody(value: unknown): RequestInit {
	return { method: "POST", body: JSON.stringify(value) };
}
