import { Navigate, Outlet, useLocation } from "react-router-dom";
import { useAuth } from "../../features/auth/AuthContext";
import type { Role } from "../../features/auth/types";

/**
 * Route guards improve usability only; the backend authorizes every request
 * independently (FRONTEND.md 8.6).
 */
export function ProtectedRoute({ roles }: { roles?: Role[] }) {
	const { user } = useAuth();
	const location = useLocation();

	if (user === null) {
		return <Navigate to="/login" replace state={{ from: location.pathname }} />;
	}
	if (roles !== undefined && !roles.includes(user.role)) {
		return <Navigate to="/unauthorized" replace />;
	}
	return <Outlet />;
}
