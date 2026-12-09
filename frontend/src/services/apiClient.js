import { API_BASE_URL } from "../config/apiConfig.js";
import { loadSession } from "../features/identity/services/session.js";
import { ApiError } from "./apiError.js";

// Shared HTTP client for every module. Use it instead of calling fetch directly:
//   import { apiClient } from "../../services/apiClient.js";
//   const courses = await apiClient.get("/courses");
//   await apiClient.post(`/courses/${id}/enrolments`);
// It adds "Authorization: Bearer <token>", sends/parses JSON, and turns errors into ApiError.
// A 401 tells AuthProvider to log the user out (token expired or invalid).
export function createApiClient({
    baseUrl = API_BASE_URL,
    fetchImpl = (...args) => fetch(...args),
    getToken = () => loadSession()?.accessToken,
} = {}) {
    let onUnauthorized = null;

    async function request(path, { method = "GET", body } = {}) {
        const headers = { Accept: "application/json" };
        if (body !== undefined) {
            headers["Content-Type"] = "application/json";
        }
        const token = getToken();
        if (token) {
            headers.Authorization = `Bearer ${token}`;
        }

        const response = await fetchImpl(`${baseUrl}${path}`, {
            method,
            headers,
            body: body === undefined ? undefined : JSON.stringify(body),
        });

        if (response.status === 204) {
            return null;
        }
        const data = await response.json().catch(() => null);

        if (!response.ok) {
            if (response.status === 401 && onUnauthorized) {
                onUnauthorized();
            }
            throw new ApiError(
                response.status,
                data?.code ?? `HTTP_${response.status}`,
                data?.message ?? "Request failed",
                { fieldErrors: data?.fieldErrors ?? [], traceId: data?.traceId ?? null },
            );
        }
        return data;
    }

    return {
        request,
        get: (path) => request(path),
        post: (path, body) => request(path, { method: "POST", body }),
        put: (path, body) => request(path, { method: "PUT", body }),
        patch: (path, body) => request(path, { method: "PATCH", body }),
        delete: (path) => request(path, { method: "DELETE" }),
        // Returns a function that removes the handler again (used as a useEffect cleanup).
        setUnauthorizedHandler(handler) {
            onUnauthorized = handler;
            return () => {
                if (onUnauthorized === handler) {
                    onUnauthorized = null;
                }
            };
        },
    };
}

export const apiClient = createApiClient();
