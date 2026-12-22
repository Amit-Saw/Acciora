export const ORDER_STATUSES = ["PLACED", "ACCEPTED", "READY", "PICKED_UP", "DELIVERED", "CANCELLED"] as const;
export type OrderStatus = typeof ORDER_STATUSES[number];

export interface Order {
	id: string;
	customer_id: string;
	restaurant_id: string;
	status: OrderStatus;
	payment_status: "PENDING" | "PAID";
	total: number;
	currency: string;
	pickup: { lat: number; lng: number };
	delivery: { lat: number; lng: number; address: string | null };
	created_at: string;
	updated_at: string;
	accepted_at: string | null;
	ready_at: string | null;
	picked_up_at: string | null;
	delivered_at: string | null;
	cancelled_at: string | null;
}

export interface OrderPage {
	orders: Order[];
	page: number;
	size: number;
	total_elements: number;
	total_pages: number;
}

export interface CreateOrder {
	restaurant_id: string;
	total: number;
	delivery_lat: number;
	delivery_lng: number;
	delivery_address?: string;
}

export function statusLabel(status: string): string {
	return status.toLowerCase().replaceAll("_", " ").replace(/^./, letter => letter.toUpperCase());
}
