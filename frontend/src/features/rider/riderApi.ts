import { useQuery } from "@tanstack/react-query";
import { apiRequest, jsonBody } from "../../shared/api/client";
import { useAuth } from "../auth/AuthContext";

export interface RiderProfile {
	id: string;
	display_name: string;
	capacity: number;
	active_assignments: number;
	available_capacity: number;
	available: boolean;
	online: boolean;
	last_seen_at: string | null;
}

export interface RiderOffer {
	offer_id: string;
	order_id: string;
	restaurant_id: string;
	status: string;
	distance_meters: number;
	created_at: string;
	expires_at: string;
	pickup: { lat: number; lng: number };
}

export interface RiderAssignment {
	id: string;
	order_id: string;
	status: string;
	order_status: string;
	assigned_at: string;
	ended_at: string | null;
	pickup: { lat: number; lng: number };
	delivery: { lat: number; lng: number };
}

export interface AssignmentsPage {
	assignments: RiderAssignment[];
	page: number;
	size: number;
	total_elements: number;
	total_pages: number;
}

export interface OfferAcceptance {
	offer_id: string;
	order_id: string;
	rider_id: string;
	assignment_id: string;
	capacity: number;
	active_assignments: number;
	available_capacity: number;
}

export function useRiderProfile(riderId: string) {
	const { user } = useAuth();
	return useQuery({
		queryKey: ["rider", user?.id, riderId],
		enabled: riderId !== "",
		queryFn: ({ signal }) => apiRequest<RiderProfile>(`/api/riders/${encodeURIComponent(riderId)}`, { signal }),
		refetchInterval: 10_000
	});
}

/** Bounded polling only while the authenticated rider screen is mounted. */
export function useRiderOffers(riderId: string) {
	const { user } = useAuth();
	return useQuery({
		queryKey: ["rider-offers", user?.id, riderId],
		enabled: riderId !== "",
		queryFn: ({ signal }) => apiRequest<{ offers: RiderOffer[] }>(
			`/api/riders/${encodeURIComponent(riderId)}/offers`, { signal }),
		refetchInterval: 2_000
	});
}

export function useRiderAssignments(riderId: string, page = 0, size = 20) {
	const { user } = useAuth();
	return useQuery({
		queryKey: ["rider-assignments", user?.id, riderId, page, size],
		enabled: riderId !== "",
		queryFn: ({ signal }) => apiRequest<AssignmentsPage>(
			`/api/riders/${encodeURIComponent(riderId)}/assignments?page=${page}&size=${size}`, { signal }),
		refetchInterval: 5_000
	});
}

export function setAvailability(riderId: string, available: boolean): Promise<RiderProfile> {
	return apiRequest<RiderProfile>(`/api/riders/${encodeURIComponent(riderId)}/availability`, {
		...jsonBody({ available }), method: "PATCH"
	});
}

export function submitLocation(riderId: string, lat: number, lng: number) {
	return apiRequest<{ riderId: string; lat: number; lng: number; online: boolean; updatedAt: string }>(
		`/api/riders/${encodeURIComponent(riderId)}/location`, jsonBody({ lat, lng }));
}

export function acceptOffer(riderId: string, offerId: string): Promise<OfferAcceptance> {
	return apiRequest<OfferAcceptance>(
		`/api/riders/${encodeURIComponent(riderId)}/offers/${encodeURIComponent(offerId)}/accept`,
		jsonBody({}));
}

export function updateOrderStatus(orderId: string, status: "PICKED_UP" | "DELIVERED") {
	return apiRequest<{ id: string; status: string }>(`/api/orders/${encodeURIComponent(orderId)}/status`,
		jsonBody({ status }));
}

export function useRiderId(): string {
	const { user } = useAuth();
	return user?.role === "RIDER" ? user.actorId : "";
}
