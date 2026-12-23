import { expect, request } from "@playwright/test";

export const API_URL = process.env.E2E_API_URL ?? "http://localhost:8080";
export const SEED_PASSWORD = process.env.E2E_SEED_PASSWORD ?? "change-me-seed";
export const SEED = {
    admin: "admin@lms.local",
    trainer: "trainer1@lms.local",
    learner: "learner1@lms.local",
};

export const JAVA_CATEGORY = process.env.E2E_CATEGORY_ID ?? "11000000-0000-4000-8000-000000000001";

export async function apiAs(email, password = SEED_PASSWORD) {
    const anonymous = await request.newContext({ baseURL: API_URL });
    const login = await anonymous.post("/api/v1/auth/login", { data: { email, password } });
    expect(login.status(), `login ${email}`).toBe(200);
    const { accessToken } = await login.json();
    await anonymous.dispose();
    const api = await request.newContext({
        baseURL: API_URL,
        extraHTTPHeaders: { Authorization: `Bearer ${accessToken}` },
    });
    const me = await (await api.get("/api/v1/users/me")).json();
    return { api, id: me.id, token: accessToken };
}

export async function ok(response, status = [200, 201]) {
    const allowed = Array.isArray(status) ? status : [status];
    expect(allowed, `${response.status()} ${response.url()} ${await response.text()}`).toContain(response.status());
    const body = await response.text();
    return body ? JSON.parse(body) : null;
}

export function uuid() {
    return crypto.randomUUID();
}
