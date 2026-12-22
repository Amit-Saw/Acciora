import { useQuery } from "@tanstack/react-query";
import { apiRequest } from "../../shared/api/client";
import { useAuth } from "../auth/AuthContext";

export interface Restaurant {
	id: string;
	name: string;
	lat: number;
	lng: number;
	address: string | null;
	accepting_orders: boolean;
}

export interface RestaurantPage {
	restaurants: Restaurant[];
	page: number;
	size: number;
	total_elements: number;
	total_pages: number;
}

export function useRestaurants(page = 0, search = "", accepting = true) {
	const { user } = useAuth();
	return useQuery({
		queryKey: ["restaurants", user?.id, { page, search, accepting }],
		enabled: user !== null,
		queryFn: ({ signal }) => {
			const params = new URLSearchParams({
				page: String(page), size: "20", accepting_orders: String(accepting)
			});
			if (search) params.set("search", search);
			return apiRequest<RestaurantPage>(`/api/restaurants?${params}`, { signal });
		}
	});
}

export function useRestaurant(id: string) {
	const { user } = useAuth();
	return useQuery({
		queryKey: ["restaurant", user?.id, id],
		enabled: user !== null && id !== "",
		queryFn: ({ signal }) => apiRequest<Restaurant>(`/api/restaurants/${encodeURIComponent(id)}`, { signal })
	});
}
