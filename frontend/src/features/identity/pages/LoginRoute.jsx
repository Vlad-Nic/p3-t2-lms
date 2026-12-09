import { Navigate, useLocation, useNavigate } from "react-router-dom";
import LoginPage from "./LoginPage.jsx";
import { useAuth } from "../auth/AuthContext.jsx";
import { homePathFor } from "../auth/roles.js";

// Always send an authenticated user to their role-specific home.
// Do not reuse a protected URL from an earlier session.
export default function LoginRoute() {
    const { authApi, user, signIn } = useAuth();
    const navigate = useNavigate();
    const location = useLocation();

    if (user) {
        return <Navigate to={homePathFor(user)} replace />;
    }

    return (
        <LoginPage
            authApi={authApi}
            notice={location.state?.notice}
            onGoToRegister={() => navigate("/register")}
            onLoggedIn={signIn}
        />
    );
}
