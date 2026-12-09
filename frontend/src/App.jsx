import { AuthProvider } from "./features/identity/auth/AuthContext.jsx";
import AppRoutes from "./routes/AppRoutes.jsx";
import { httpAuthApi } from "./features/identity/services/authApi.js";
import { mockAuthApi } from "./features/identity/mocks/authMock.js";
import { USE_MOCK_API } from "./config/apiConfig.js";

const defaultAuthApi = USE_MOCK_API ? mockAuthApi : httpAuthApi;

// App = auth state + routes. The router itself is in main.jsx (tests use MemoryRouter).
export default function App({ authApi = defaultAuthApi }) {
    return (
        <AuthProvider authApi={authApi}>
            <AppRoutes />
        </AuthProvider>
    );
}
