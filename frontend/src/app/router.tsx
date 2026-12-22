import { Navigate, Route, Routes } from "react-router-dom";
import { useAuth } from "../features/auth/AuthContext";
import { LoginPage } from "../features/auth/pages/LoginPage";
import { RegisterPage } from "../features/auth/pages/RegisterPage";
import { RoleHomePage } from "../features/auth/pages/RoleHomePage";
import { NotFoundPage, UnauthorizedPage } from "../features/auth/pages/StatusPages";
import { ROLE_HOME } from "../features/auth/roles";
import { ProtectedRoute } from "../shared/components/ProtectedRoute";
import { AppLayout } from "../shared/layouts/AppLayout";

function RootRedirect() {
	const { user } = useAuth();
	return <Navigate to={user === null ? "/login" : ROLE_HOME[user.role]} replace />;
}

export function AppRoutes() {
	return (
		<Routes>
			<Route path="/" element={<RootRedirect />} />
			<Route path="/login" element={<LoginPage />} />
			<Route path="/register" element={<RegisterPage />} />
			<Route path="/unauthorized" element={<UnauthorizedPage />} />
			<Route element={<ProtectedRoute />}>
				<Route element={<AppLayout />}>
					<Route path="/customer" element={<RoleHomePage role="CUSTOMER" />} />
					<Route path="/restaurant" element={<RoleHomePage role="RESTAURANT" />} />
					<Route path="/rider" element={<RoleHomePage role="RIDER" />} />
					<Route path="/admin" element={<RoleHomePage role="ADMIN" />} />
				</Route>
			</Route>
			<Route path="*" element={<NotFoundPage />} />
		</Routes>
	);
}
