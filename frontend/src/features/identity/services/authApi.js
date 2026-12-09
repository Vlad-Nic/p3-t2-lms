import { API_BASE_URL } from "../../../config/apiConfig.js";
import { AuthApiError } from "./authErrors.js";

// Real HTTP client for the identity endpoints.
// fetchImpl is a parameter so tests can pass a fake fetch.
export function createAuthApi(fetchImpl = (...args) => fetch(...args)) {
    async function post(path, body) {
        const response = await fetchImpl(`${API_BASE_URL}${path}`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(body),
        });
        const data = await response.json().catch(() => ({}));
        if (!response.ok) {
            throw new AuthApiError(response.status, data.code, data.message);
        }
        return data;
    }

    return {
        login: (credentials) => post("/auth/login", credentials),
        register: (details) => post("/auth/register", details),
    };
}

export const httpAuthApi = createAuthApi();
