import { createAuthApi } from "../services/authApi.js";
import { AuthApiError, toUserMessage } from "../services/authErrors.js";

function fakeFetch(status, body) {
    return jest.fn().mockResolvedValue({
        ok: status >= 200 && status < 300,
        status,
        json: () => Promise.resolve(body),
    });
}

test("login POSTs JSON credentials to /api/v1/auth/login", async () => {
    const fetchImpl = fakeFetch(200, { accessToken: "t", user: { id: 1 } });
    const api = createAuthApi(fetchImpl);

    const result = await api.login({ email: "a@b.co", password: "pw" });

    expect(result.accessToken).toBe("t");
    expect(fetchImpl).toHaveBeenCalledWith("/api/v1/auth/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email: "a@b.co", password: "pw" }),
    });
});

test("non-2xx responses become AuthApiError with the backend code", async () => {
    const api = createAuthApi(fakeFetch(401, { code: "UNAUTHORIZED", message: "Bad credentials" }));

    await expect(api.login({ email: "a@b.co", password: "x" })).rejects.toMatchObject({
        name: "AuthApiError",
        status: 401,
        code: "UNAUTHORIZED",
    });
});

test("a response without a JSON body still produces an AuthApiError", async () => {
    const fetchImpl = jest.fn().mockResolvedValue({ ok: false, status: 500, json: () => Promise.reject(new Error("no body")) });

    await expect(createAuthApi(fetchImpl).login({})).rejects.toMatchObject({ status: 500 });
});

test("toUserMessage maps statuses to safe messages", () => {
    expect(toUserMessage(new AuthApiError(401))).toBe("Invalid email or password.");
    expect(toUserMessage(new AuthApiError(403))).toMatch(/inactive/);
    expect(toUserMessage(new AuthApiError(409))).toMatch(/already exists/);
    expect(toUserMessage(new AuthApiError(400, "VALIDATION_FAILED", "Email is invalid"))).toBe("Email is invalid");
    expect(toUserMessage(new AuthApiError(400))).toBe("Please check the form and try again.");
    expect(toUserMessage(new AuthApiError(500))).toBe("Something went wrong. Please try again.");
    expect(toUserMessage(new Error("x"))).toBe("Something went wrong. Please try again.");
});

test("register POSTs the details to /api/v1/auth/register", async () => {
    const fetchImpl = fakeFetch(201, { id: 100, email: "n@lms.dev" });

    const result = await createAuthApi(fetchImpl).register({ email: "n@lms.dev" });

    expect(result.id).toBe(100);
    expect(fetchImpl.mock.calls[0][0]).toBe("/api/v1/auth/register");
});

test("AuthApiError is an ApiError, so shared error handling recognises it", async () => {
    const { AuthApiError, toUserMessage } = await import("../services/authErrors.js");
    const { ApiError } = await import("../../../services/apiError.js");

    const error = new AuthApiError(409, "EMAIL_ALREADY_REGISTERED", "taken");
    expect(error).toBeInstanceOf(ApiError);
    expect(error.name).toBe("AuthApiError");
    expect(toUserMessage(new ApiError(403, "ACCOUNT_INACTIVE", "x"))).toBe(
        "This account is inactive. Contact an administrator.",
    );
});

test("the default client uses the browser's fetch", async () => {
    const { httpAuthApi } = await import("../services/authApi.js");
    global.fetch = jest.fn().mockResolvedValue({ ok: true, json: () => Promise.resolve({ id: 1 }) });

    await expect(httpAuthApi.register({ email: "a@b.co" })).resolves.toEqual({ id: 1 });
    expect(global.fetch.mock.calls[0][0]).toBe("/api/v1/auth/register");
    delete global.fetch;
});
