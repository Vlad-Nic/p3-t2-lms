import { Outlet, useNavigate } from "react-router-dom";
import NavBar from "../organisms/NavBar.jsx";
import { useAuth } from "../../features/identity/auth/AuthContext.jsx";
import NotificationCenter from "../../features/notifications/NotificationCenter.jsx";
import { previewNotifications } from "../../features/notifications/mocks/previewNotifications.js";
import { USE_MOCK_API } from "../../config/apiConfig.js";

// Template: nav bar (with the M6 notification bell) on top, the current page below.
// Used by every logged-in page. Look: lms-* classes in src/styles/theme.css.
export default function AppLayout() {
    const { user, signOut } = useAuth();
    const navigate = useNavigate();

    return (
        <div className="lms-shell">
            <header className="lms-header">
                <NavBar
                    user={user}
                    // key: a different user gets a fresh notification list
                    actions={
                        <NotificationCenter
                            key={user.id}
                            initialNotifications={USE_MOCK_API ? previewNotifications : undefined}
                            loadFromApi={!USE_MOCK_API}
                        />
                    }
                    onLogout={() => {
                        signOut();
                        navigate("/login", { replace: true, state: null });
                    }}
                />
            </header>
            <main className="lms-main">
                <Outlet />
            </main>
        </div>
    );
}
