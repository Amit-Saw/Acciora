import { lazy, Suspense } from "react";
import { Navigate, Route, Routes } from "react-router-dom";
import { useAuth } from "../features/auth/AuthContext";
import { LoginPage } from "../features/auth/pages/LoginPage";
import { RegisterPage } from "../features/auth/pages/RegisterPage";
import { NotFoundPage, UnauthorizedPage } from "../features/auth/pages/StatusPages";
import { ROLE_HOME } from "../features/auth/roles";
import { ProtectedRoute } from "../shared/components/ProtectedRoute";
import { AppLayout } from "../shared/layouts/AppLayout";
import { RestaurantsPage } from "../features/restaurants/RestaurantsPage";
import { CreateOrderPage } from "../features/orders/CreateOrderPage";
import { OrdersPage } from "../features/orders/OrdersPage";
import { OrderDetailsPage } from "../features/orders/OrderDetailsPage";
import { CustomerOverviewPage, RestaurantOverviewPage } from "../features/orders/OverviewPages";
import { RiderDashboardPage } from "../features/rider/RiderDashboardPage";
import { RiderOffersPage } from "../features/rider/RiderOffersPage";
import { RiderAssignmentDetailsPage, RiderAssignmentsPage } from "../features/rider/RiderAssignmentsPage";

// The tracking page pulls in Leaflet; keep it out of the initial bundle.
const OrderTrackingPage = lazy(() => import("../features/tracking/OrderTrackingPage")
	.then(module => ({ default: module.OrderTrackingPage })));
import { SupportPanel } from "../features/support/SupportPanel";
import { AdminDelaysPage, AdminOrdersPage, AdminOverviewPage } from "../features/admin/AdminPages";

function RootRedirect() {
	const { user } = useAuth();
	return <Navigate to={user === null ? "/login" : ROLE_HOME[user.role]} replace />;
}

export function AppRoutes() {
	return (
		<Suspense fallback={<p role="status" className="p-4 text-sm text-muted">Loading…</p>}>
			<Routes>
			<Route path="/" element={<RootRedirect />} />
			<Route path="/login" element={<LoginPage />} />
			<Route path="/register" element={<RegisterPage />} />
			<Route path="/unauthorized" element={<UnauthorizedPage />} />
			<Route element={<ProtectedRoute />}>
				<Route element={<AppLayout />}>
					<Route element={<ProtectedRoute roles={["CUSTOMER"]} />}>
						<Route path="/customer" element={<CustomerOverviewPage />} />
						<Route path="/customer/restaurants" element={<RestaurantsPage />} />
						<Route path="/customer/orders/new" element={<CreateOrderPage />} />
						<Route path="/customer/orders" element={<OrdersPage />} />
						<Route path="/customer/orders/:id" element={<OrderDetailsPage />} />
						<Route path="/customer/orders/:id/track" element={<OrderTrackingPage />} />
						<Route path="/customer/support" element={<SupportPanel variant="customer" />} />
					</Route>
					<Route element={<ProtectedRoute roles={["RESTAURANT"]} />}>
						<Route path="/restaurant" element={<RestaurantOverviewPage />} />
						<Route path="/restaurant/orders" element={<OrdersPage />} />
						<Route path="/restaurant/orders/:id" element={<OrderDetailsPage />} />
					</Route>
					<Route element={<ProtectedRoute roles={["RIDER"]} />}>
						<Route path="/rider" element={<RiderDashboardPage />} />
						<Route path="/rider/offers" element={<RiderOffersPage />} />
						<Route path="/rider/assignments" element={<RiderAssignmentsPage />} />
						<Route path="/rider/assignments/:id" element={<RiderAssignmentDetailsPage />} />
					</Route>
					<Route element={<ProtectedRoute roles={["ADMIN"]} />}>
						<Route path="/admin" element={<AdminOverviewPage />} />
						<Route path="/admin/orders" element={<AdminOrdersPage />} />
						<Route path="/admin/delays" element={<AdminDelaysPage />} />
						<Route path="/admin/support" element={<SupportPanel variant="admin" />} />
					</Route>
				</Route>
			</Route>
			<Route path="*" element={<NotFoundPage />} />
		</Routes>
		</Suspense>
	);
}
