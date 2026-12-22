import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { apiRequest } from "../../shared/api/client";
import { useAuth } from "../auth/AuthContext";
import type { OrderPage, OrderStatus } from "../orders/types";

export interface AdminOverview {
	orders: { total: number; active: number; delivered: number; cancelled: number; delayed: number };
	riders: { total: number; online: number; available: number; active_assignments: number; total_capacity: number };
	dispatch: { pending_jobs: number; pending_offers: number; expired_offers: number };
	payments: { confirmed_orders: number; pending_orders: number };
	generated_at: string;
}

export interface DelayedOrder {
	order_id: string;
	status: string;
	primary_reason: string;
	delay_minutes: number | null;
	rider_id: string | null;
	evaluated_at: string;
	supporting_reasons: string[];
}

export interface DelayedOrderPage {
	orders: DelayedOrder[];
	page: number;
	size: number;
	total_elements: number;
	total_pages: number;
}

export function useAdminOverview() {
	const { user } = useAuth();
	return useQuery({
		queryKey: ["admin-overview", user?.id],
		enabled: user?.role === "ADMIN",
		queryFn: ({ signal }) => apiRequest<AdminOverview>("/api/admin/overview", { signal }),
		refetchInterval: 15_000
	});
}

export function useAdminOrders(page: number, status: OrderStatus | "", paymentStatus: "PENDING" | "PAID" | "") {
	const { user } = useAuth();
	return useQuery({
		queryKey: ["admin-orders", user?.id, { page, status, paymentStatus }],
		enabled: user?.role === "ADMIN",
		placeholderData: keepPreviousData,
		queryFn: ({ signal }) => {
			const params = new URLSearchParams({ page: String(page), size: "20" });
			if (status) params.set("status", status);
			if (paymentStatus) params.set("payment_status", paymentStatus);
			return apiRequest<OrderPage>(`/api/admin/orders?${params}`, { signal });
		}
	});
}

export function useAdminDelays(page: number, reason: string) {
	const { user } = useAuth();
	return useQuery({
		queryKey: ["admin-delays", user?.id, { page, reason }],
		enabled: user?.role === "ADMIN",
		placeholderData: keepPreviousData,
		queryFn: ({ signal }) => {
			const params = new URLSearchParams({ page: String(page), size: "20" });
			if (reason) params.set("reason", reason);
			return apiRequest<DelayedOrderPage>(`/api/admin/delays?${params}`, { signal });
		}
	});
}
