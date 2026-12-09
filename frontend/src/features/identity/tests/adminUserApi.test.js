import { createAdminUserApi } from "../services/adminUserApi.js";

function fakeClient() {
    return {
        get: jest.fn().mockResolvedValue({ items: [] }),
        patch: jest.fn().mockResolvedValue({ id: 7, active: false }),
        put: jest.fn().mockResolvedValue({ id: 7, roles: ["TRAINER"] }),
    };
}

test("listUsers sends page, size and a trimmed search", async () => {
    const client = fakeClient();
    await createAdminUserApi(client).listUsers({ search: "  tina ", page: 2, size: 10 });
    expect(client.get).toHaveBeenCalledWith("/admin/users?page=2&size=10&search=tina");
});

test("listUsers leaves out an empty search and uses defaults", async () => {
    const client = fakeClient();
    await createAdminUserApi(client).listUsers();
    expect(client.get).toHaveBeenCalledWith("/admin/users?page=0&size=20");
});

test("updateUserStatus and updateUserRoles call the admin endpoints", async () => {
    const client = fakeClient();
    const api = createAdminUserApi(client);

    await expect(api.updateUserStatus(7, false)).resolves.toEqual({ id: 7, active: false });
    expect(client.patch).toHaveBeenCalledWith("/admin/users/7/status", { active: false });

    await api.updateUserRoles(7, ["TRAINER"]);
    expect(client.put).toHaveBeenCalledWith("/admin/users/7/roles", { roles: ["TRAINER"] });
});

test("the default instance goes through the shared apiClient with the saved token", async () => {
    const { adminUserApi } = await import("../services/adminUserApi.js");
    const { saveSession, clearSession } = await import("../services/session.js");
    const originalFetch = globalThis.fetch;
    globalThis.fetch = jest.fn().mockResolvedValue({
        ok: true,
        status: 200,
        json: () => Promise.resolve({ items: [] }),
    });
    try {
        saveSession({ accessToken: "test-token-not-a-real-jwt", user: { id: 1, roles: ["ADMIN"] } });
        await adminUserApi.listUsers();
        const [url, options] = globalThis.fetch.mock.calls[0];
        expect(url).toBe("/api/v1/admin/users?page=0&size=20");
        expect(options.headers.Authorization).toBe("Bearer test-token-not-a-real-jwt");
    } finally {
        globalThis.fetch = originalFetch;
        clearSession();
    }
});
