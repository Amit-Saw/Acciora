import { useQuery } from "@tanstack/react-query";
import { apiRequest, jsonBody } from "../../shared/api/client";
import { useAuth } from "../auth/AuthContext";
import type { CreateOrder, Order, OrderPage, OrderStatus } from "./types";

export function useOrders(page = 0, status = "") {
	const { user } = useAuth();
	return useQuery({
		queryKey: ["orders", user?.id, { page, status }],
		enabled: user !== null,
		queryFn: ({ signal }) => {
			const params = new URLSearchParams({ page: String(page), size: "20" });
			if (status) params.set("status", status);
			return apiRequest<OrderPage>(`/api/orders?${params}`, { signal });
		},
		refetchInterval: 15_000
	});
}

export function useOrder(id: string) {
	const { user } = useAuth();
	return useQuery({
		queryKey: ["order", user?.id, id],
		enabled: user !== null && id !== "",
		queryFn: ({ signal }) => apiRequest<Order>(`/api/orders/${encodeURIComponent(id)}`, { signal }),
		refetchInterval: query => ["DELIVERED", "CANCELLED"].includes(query.state.data?.status ?? "")
			? false : 10_000
	});
}

export function createOrder(payload: CreateOrder, key: string): Promise<Order> {
	return apiRequest<Order>("/api/orders", {
		...jsonBody(payload), headers: { "Idempotency-Key": key }
	});
}

export function updateOrder(id: string, status: OrderStatus): Promise<Order> {
	return apiRequest<Order>(`/api/orders/${encodeURIComponent(id)}/status`, jsonBody({ status }));
}
