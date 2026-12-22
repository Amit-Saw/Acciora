export type Role = "CUSTOMER" | "RESTAURANT" | "RIDER" | "ADMIN";

export interface AuthUser {
	id: string;
	actorId: string;
	displayName: string;
	role: Role;
	email?: string;
}

export interface LoginResponse {
	access_token: string;
	token_type: string;
	expires_in: number;
	user: {
		id: string;
		actor_id: string;
		display_name: string;
		role: Role;
	};
}

export interface RegisterResponse {
	user_id: string;
	customer_id: string;
	email: string;
	display_name: string;
	role: Role;
}
