import type { Role } from "./types";

export const ROLE_HOME: Record<Role, string> = {
	CUSTOMER: "/customer",
	RESTAURANT: "/restaurant",
	RIDER: "/rider",
	ADMIN: "/admin"
};

export const ROLE_LABEL: Record<Role, string> = {
	CUSTOMER: "Customer",
	RESTAURANT: "Restaurant",
	RIDER: "Rider",
	ADMIN: "Administrator"
};

export interface NavItem {
	to: string;
	label: string;
}

/** Only implemented destinations are listed; each later task extends its role. */
export function navigationFor(role: Role): NavItem[] {
	return [{ to: ROLE_HOME[role], label: "Overview" }];
}
