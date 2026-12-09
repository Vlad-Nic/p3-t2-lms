import { apiClient as sharedApiClient } from "../../../services/apiClient.js";

// Admin user management endpoints (backend: /api/v1/admin/users, ADMIN only).
// Goes through the shared apiClient, so the token, error format and 401 logout
// work the same as everywhere else. The client is injectable for tests.
export function createAdminUserApi(client = sharedApiClient) {
    return {
        listUsers({ search = "", page = 0, size = 20 } = {}) {
            const params = new URLSearchParams({ page: String(page), size: String(size) });
            const text = search.trim();
            if (text) {
                params.set("search", text);
            }
            return client.get(`/admin/users?${params}`);
        },
        updateUserStatus(userId, active) {
            return client.patch(`/admin/users/${userId}/status`, { active });
        },
        updateUserRoles(userId, roles) {
            return client.put(`/admin/users/${userId}/roles`, { roles });
        },
    };
}

export const adminUserApi = createAdminUserApi();
