import { createApiClient, apiClient } from "./apiClient.js";
import { ApiError } from "./apiError.js";
import { saveSession, clearSession } from "../features/identity/services/session.js";

function jsonResponse(status, body) {
    return {
        ok: status >= 200 && status < 300,
        status,
        json: () => (body === undefined ? Promise.reject(new Error("no body")) : Promise.resolve(body)),
    };
}

function clientReturning(response, token = "tok") {
    const fetchImpl = jest.fn().mockResolvedValue(response);
    const client = createApiClient({ baseUrl: "/api/v1", fetchImpl, getToken: () => token });
    return { client, fetchImpl };
}

afterEach(() => clearSession());

test("GET sends the bearer token and returns the JSON body", async () => {
    const { client, fetchImpl } = clientReturning(jsonResponse(200, [{ id: 1 }]));

    await expect(client.get("/courses")).resolves.toEqual([{ id: 1 }]);

    const [url, options] = fetchImpl.mock.calls[0];
    expect(url).toBe("/api/v1/courses");
    expect(options.method).toBe("GET");
    expect(options.headers.Authorization).toBe("Bearer tok");
    expect(options.headers["Content-Type"]).toBeUndefined();
    expect(options.body).toBeUndefined();
});

test("POST, PUT and PATCH send a JSON body", async () => {
    const { client, fetchImpl } = clientReturning(jsonResponse(201, { id: 9 }));

    await client.post("/things", { name: "a" });
    await client.put("/things/9", { name: "b" });
    await client.patch("/things/9", { name: "c" });

    expect(fetchImpl.mock.calls.map(([, o]) => [o.method, o.body, o.headers["Content-Type"]])).toEqual([
        ["POST", '{"name":"a"}', "application/json"],
        ["PUT", '{"name":"b"}', "application/json"],
        ["PATCH", '{"name":"c"}', "application/json"],
    ]);
});

test("DELETE with 204 No Content returns null", async () => {
    const { client, fetchImpl } = clientReturning({ ok: true, status: 204, json: jest.fn() });

    await expect(client.delete("/things/9")).resolves.toBeNull();
    expect(fetchImpl.mock.calls[0][1].method).toBe("DELETE");
});

test("no token means no Authorization header", async () => {
    const { client, fetchImpl } = clientReturning(jsonResponse(200, {}), null);

    await client.get("/public");

    expect(fetchImpl.mock.calls[0][1].headers.Authorization).toBeUndefined();
});

test("an error response becomes an ApiError with the backend fields", async () => {
    const body = {
        status: 409,
        code: "ALREADY_ENROLLED",
        message: "Learner is already enrolled",
        fieldErrors: [],
        traceId: "abc123",
    };
    const { client } = clientReturning(jsonResponse(409, body));

    const error = await client.post("/courses/1/enrolments").catch((e) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 409, code: "ALREADY_ENROLLED", traceId: "abc123" });
    expect(error.message).toBe("Learner is already enrolled");
});

test("an error without a JSON body still becomes an ApiError", async () => {
    const { client } = clientReturning(jsonResponse(502));

    const error = await client.get("/x").catch((e) => e);

    expect(error).toMatchObject({ status: 502, code: "HTTP_502", fieldErrors: [], traceId: null });
    expect(error.message).toBe("Request failed");
});

test("401 calls the unauthorized handler; removing it stops the calls", async () => {
    const { client } = clientReturning(jsonResponse(401, { code: "UNAUTHORIZED", message: "no" }));
    const handler = jest.fn();
    const remove = client.setUnauthorizedHandler(handler);

    await expect(client.get("/users/me")).rejects.toBeInstanceOf(ApiError);
    expect(handler).toHaveBeenCalledTimes(1);

    remove();
    await expect(client.get("/users/me")).rejects.toBeInstanceOf(ApiError);
    expect(handler).toHaveBeenCalledTimes(1);
});

test("removing an old handler does not remove a newer one", async () => {
    const { client } = clientReturning(jsonResponse(401, {}));
    const first = jest.fn();
    const second = jest.fn();
    const removeFirst = client.setUnauthorizedHandler(first);
    client.setUnauthorizedHandler(second);

    removeFirst();
    await client.get("/x").catch(() => {});

    expect(first).not.toHaveBeenCalled();
    expect(second).toHaveBeenCalledTimes(1);
});

test("other errors do not call the unauthorized handler", async () => {
    const { client } = clientReturning(jsonResponse(403, { code: "FORBIDDEN" }));
    const handler = jest.fn();
    client.setUnauthorizedHandler(handler);

    await client.get("/admin").catch(() => {});

    expect(handler).not.toHaveBeenCalled();
});

test("the shared client reads the token from the saved session", async () => {
    const fetchSpy = jest.fn().mockResolvedValue(jsonResponse(200, { ok: true }));
    global.fetch = fetchSpy;
    saveSession({ accessToken: "from-session", user: { id: 1 } });

    await apiClient.get("/users/me");

    expect(fetchSpy.mock.calls[0][0]).toBe("/api/v1/users/me");
    expect(fetchSpy.mock.calls[0][1].headers.Authorization).toBe("Bearer from-session");
    delete global.fetch;
});
