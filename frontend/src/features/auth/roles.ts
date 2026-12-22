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
	const items = [{ to: ROLE_HOME[role], label: "Overview" }];
	if (role === "CUSTOMER") {
		items.push({ to: "/customer/restaurants", label: "Restaurants" }, { to: "/customer/orders", label: "Orders" },
			{ to: "/customer/support", label: "Support" });
	}
	if (role === "RESTAURANT") items.push({ to: "/restaurant/orders", label: "Orders" });
	if (role === "RIDER") {
		items.push({ to: "/rider/offers", label: "Offers" }, { to: "/rider/assignments", label: "Assignments" });
	}
	if (role === "ADMIN") {
		items.push({ to: "/admin/orders", label: "Orders" }, { to: "/admin/delays", label: "Delays" },
			{ to: "/admin/support", label: "Support" });
	}
	return items;
}
