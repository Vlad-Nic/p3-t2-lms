import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { loadSession, clearSession } from "../services/session.js";
import { apiClient as defaultApiClient } from "../../../services/apiClient.js";

const AuthContext = createContext(null);

// Holds the logged-in user for the whole app. Any component can read it with useAuth().
// If any backend call answers 401 (token expired or invalid), the user is logged out and
// ProtectedRoute sends them to /login.
export function AuthProvider({ authApi, apiClient = defaultApiClient, children }) {
    const [user, setUser] = useState(() => loadSession()?.user ?? null);

    const signOut = useCallback(() => {
        clearSession();
        setUser(null);
    }, []);

    useEffect(() => apiClient.setUnauthorizedHandler(signOut), [apiClient, signOut]);

    const value = useMemo(
        () => ({
            authApi,
            user,
            signIn: (loggedInUser) => setUser(loggedInUser),
            signOut,
        }),
        [authApi, user, signOut],
    );

    return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
    const context = useContext(AuthContext);
    if (!context) {
        throw new Error("useAuth must be used inside <AuthProvider>");
    }
    return context;
}
