import { Navigate, Outlet, useLocation } from "react-router-dom";
import { useAuth } from "./AuthContext.jsx";
import { ALL_ROLES, hasAnyRole } from "./roles.js";

// Route guard. Not logged in: go to /login and come back afterwards.
// Logged in without the role: go to /forbidden (403).
// This only controls what the UI shows; the backend must still check every request.
export default function ProtectedRoute({ allowedRoles = ALL_ROLES }) {
    const { user } = useAuth();
    const location = useLocation();

    if (!user) {
        return <Navigate to="/login" replace state={{ from: location.pathname }} />;
    }
    if (!hasAnyRole(user, allowedRoles)) {
        return <Navigate to="/forbidden" replace />;
    }
    return <Outlet />;
}
