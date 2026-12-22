import { apiRequest, jsonBody } from "../../shared/api/client";
import type { LoginResponse, RegisterResponse } from "./types";

export function loginRequest(email: string, password: string): Promise<LoginResponse> {
	return apiRequest<LoginResponse>("/api/auth/login", jsonBody({ email, password }));
}

export function registerRequest(input: {
	email: string;
	password: string;
	displayName: string;
}): Promise<RegisterResponse> {
	return apiRequest<RegisterResponse>("/api/auth/register", jsonBody({
		email: input.email,
		password: input.password,
		display_name: input.displayName,
		role: "CUSTOMER"
	}));
}
