import { Navigate, useNavigate } from "react-router-dom";
import RegisterPage from "./RegisterPage.jsx";
import { useAuth } from "../auth/AuthContext.jsx";
import { homePathFor } from "../auth/roles.js";

// Connects RegisterPage to the router: after registering, go to /login with a notice.
export default function RegisterRoute() {
    const { authApi, user } = useAuth();
    const navigate = useNavigate();

    if (user) {
        return <Navigate to={homePathFor(user)} replace />;
    }

    return (
        <RegisterPage
            authApi={authApi}
            onGoToLogin={() => navigate("/login")}
            onRegistered={(email) =>
                navigate("/login", { state: { notice: `Account created for ${email}. You can now log in.` } })
            }
        />
    );
}
