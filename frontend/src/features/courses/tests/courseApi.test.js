import { createCourseApi, CourseApiError, getCourse } from "../services/courseApi.js";
import { createApiClient, apiClient } from "../../../services/apiClient.js";
import { saveSession, clearSession } from "../../identity/services/session.js";

// Fake HTTP responses exist only in tests, never as production fallback data.
const course = { id: 101, title: "Java Basics", description: "Java fundamentals." };
const category = { id: 3, name: "Programming" };
// What the server sends: the list is called "content".
const page = (content) => ({ content, page: 0, size: 20, totalElements: content.length, totalPages: content.length ? 1 : 0 });
// What courseApi gives the pages: the same list, called "items".
const asItems = ({ content, ...rest }) => ({ items: content, ...rest });
function response(body, status = 200) {
    return { ok: status >= 200 && status < 300, status, json: jest.fn().mockResolvedValue(body) };
}
// Build a real shared apiClient with a fake fetch, then give it to the course API.
// This tests Module 2 through the same client the rest of the app uses.
function setup(result = response(course), token = "test-token-not-a-real-jwt") {
    const fetchImpl = jest.fn().mockResolvedValue(result);
    const client = createApiClient({ baseUrl: "/api/v1", fetchImpl, getToken: () => token });
    const api = createCourseApi({ client });
    return { api, client, fetchImpl };
}
afterEach(() => { clearSession(); jest.restoreAllMocks(); });

test("reads a selected course through the shared client with the bearer token and no GET body", async () => {
    const { api, fetchImpl } = setup();
    await expect(api.getCourse(101)).resolves.toEqual(course);
    const [url, options] = fetchImpl.mock.calls[0];
    expect(url).toBe("/api/v1/courses/101");
    expect(options.method).toBe("GET");
    expect(options.headers).toEqual({ Accept: "application/json", Authorization: "Bearer test-token-not-a-real-jwt" });
    expect(options.body).toBeUndefined();
});

test("encodes search filters and preserves the catalogue array contract", async () => {
    const { api, fetchImpl } = setup(response(page([course])));
    await expect(api.searchCourses({ query: " Java & React ", categoryId: "3" })).resolves.toEqual([course]);
    expect(fetchImpl.mock.calls[0][0]).toBe("/api/v1/courses?q=Java+%26+React&categoryId=3&page=0&size=20");
});

test("makes pagination totals available through a separate full-page method", async () => {
    const result = page([course]);
    const { api } = setup(response(result));
    await expect(api.searchCoursesPage()).resolves.toEqual(asItems(result));
});

test("returns an empty page as a real empty list", async () => {
    const { api } = setup(response(page([])));
    await expect(api.searchCourses()).resolves.toEqual([]);
});

test("returns category pagination without pretending the first page is every category", async () => {
    const { api } = setup(response(page([category])));
    await expect(api.listCategories()).resolves.toEqual(asItems(page([category])));
});

test.each([
    ["createCourse", [{ title: "New course" }], "/courses", "POST", course],
    ["updateCourse", [101, { title: "Updated" }], "/courses/101", "PUT", course],
    ["publishCourse", [101], "/courses/101/publish", "PATCH", course],
    ["archiveCourse", [101], "/courses/101/archive", "PATCH", course],
    ["createCategory", [{ name: "Programming" }], "/categories", "POST", category],
    ["updateCategory", [3, { name: "Programming" }], "/categories/3", "PUT", category],
])("%s uses the expected method, URL and JSON payload", async (name, args, path, method, body) => {
    const { api, fetchImpl } = setup(response(body));
    await expect(api[name](...args)).resolves.toEqual(body);
    const [url, options] = fetchImpl.mock.calls[0];
    expect(url).toBe(`/api/v1${path}`);
    expect(options.method).toBe(method);
    if (method === "POST" || method === "PUT") {
        expect(JSON.parse(options.body)).toEqual(args[args.length - 1]);
        expect(options.headers["Content-Type"]).toBe("application/json");
    } else {
        expect(options.body).toBeUndefined();
    }
});

test.each([
    ["softDeleteCourse", 101, "/courses/101"],
    ["softDeleteCategory", 3, "/categories/3"],
])("%s accepts 204 without parsing a nonexistent JSON body", async (name, id, path) => {
    const result = response(undefined, 204);
    const { api, fetchImpl } = setup(result);
    await expect(api[name](id)).resolves.toBeUndefined();
    expect(fetchImpl.mock.calls[0][0]).toBe(`/api/v1${path}`);
    expect(fetchImpl.mock.calls[0][1].method).toBe("DELETE");
    expect(result.json).not.toHaveBeenCalled();
});

test("rejects a delete that unexpectedly returns a body", async () => {
    const { api } = setup(response({ deleted: true }));
    await expect(api.softDeleteCourse(101)).rejects.toMatchObject({ code: "INVALID_RESPONSE" });
});

test("rejects an empty 204 where a course was expected", async () => {
    const { api } = setup(response(undefined, 204));
    await expect(api.getCourse(101)).rejects.toMatchObject({ code: "INVALID_RESPONSE" });
});

test.each([400, 401, 403, 404, 409, 500])("preserves HTTP error status %s without leaking backend messages", async (status) => {
    const { api } = setup(response({ code: "COURSE_ERROR", message: "Private SQL details" }, status));
    await expect(api.getCourse(101)).rejects.toMatchObject({
        name: "CourseApiError", status, code: "COURSE_ERROR",
        message: "The request could not be completed.",
    });
});

test("replaces an unsafe backend error code with a generic one", async () => {
    const { api } = setup(response({ code: "select * from users;" }, 500));
    await expect(api.getCourse(101)).rejects.toMatchObject({ status: 500, code: "HTTP_ERROR" });
});

test("retains validation field errors but not extra backend values", async () => {
    const { api } = setup(response({
        fieldErrors: [{ field: "title", message: "Required", rejectedValue: "private" }, null],
    }, 400));
    await expect(api.createCourse({})).rejects.toMatchObject({
        status: 400, fieldErrors: [{ field: "title", message: "Required" }],
    });
});

test("preserves a non-JSON error status instead of turning it into success", async () => {
    const result = response(null, 403);
    result.json.mockRejectedValue(new SyntaxError("HTML"));
    const { api } = setup(result);
    await expect(api.getCourse(101)).rejects.toMatchObject({ status: 403, code: "HTTP_403" });
});

test("reports a network failure once without automatically repeating a write", async () => {
    const { api, fetchImpl } = setup();
    fetchImpl.mockRejectedValue(new TypeError("Failed to fetch"));
    await expect(api.createCourse({ title: "New" })).rejects.toMatchObject({ status: 0, code: "NETWORK_ERROR" });
    expect(fetchImpl).toHaveBeenCalledTimes(1);
});

test.each([null, "text", ["array"]])("rejects a non-object request body before HTTP: %p", async (body) => {
    const { api, fetchImpl } = setup();
    await expect(api.createCourse(body)).rejects.toMatchObject({ status: 400, code: "INVALID_BODY" });
    expect(fetchImpl).not.toHaveBeenCalled();
});

test.each([null, {}, [], { ...course, id: 102 }])("rejects malformed or mismatched course details: %p", async (body) => {
    const { api } = setup(response(body));
    await expect(api.getCourse(101)).rejects.toBeInstanceOf(CourseApiError);
});

test.each([{}, { ...category, id: 4 }])("rejects malformed or mismatched category data: %p", async (body) => {
    const { api } = setup(response(body));
    await expect(api.updateCategory(3, { name: "Programming" })).rejects.toMatchObject({ code: "INVALID_RESPONSE" });
});

test.each([
    { ...page([course]), totalPages: 8 },
    { ...page([course]), content: {} },
    { ...page([course]), content: [null] },
    { ...page([course]), page: 1 },
    { ...page([course]), totalElements: 2 },
])("rejects inconsistent page data", async (body) => {
    const { api } = setup(response(body));
    await expect(api.searchCourses()).rejects.toMatchObject({ code: "INVALID_RESPONSE" });
});

test("rejects duplicate list IDs even when one is a numeric string", async () => {
    const { api } = setup(response(page([course, { ...course, id: "101" }])));
    await expect(api.searchCourses()).rejects.toMatchObject({ code: "INVALID_RESPONSE" });
});

test.each([null, "", 0, -1, "101/other", Number.MAX_SAFE_INTEGER + 1])(
    "rejects an invalid ID before making a request: %p", async (id) => {
        const { api, fetchImpl } = setup();
        await expect(Promise.resolve().then(() => api.getCourse(id))).rejects.toMatchObject({ status: 400 });
        expect(fetchImpl).not.toHaveBeenCalled();
    },
);

test.each([{ page: -1 }, { page: 2147483648 }, { size: 101 }, { size: 0 }, { query: null }])(
    "rejects invalid pagination/search input before HTTP", async (filters) => {
        const { api, fetchImpl } = setup();
        await expect(api.searchCourses(filters)).rejects.toMatchObject({ status: 400 });
        expect(fetchImpl).not.toHaveBeenCalled();
    },
);

// The reason for using the shared client: an expired or invalid token logs the user out.
test("a 401 from a course call triggers the app's logout handler", async () => {
    const { api, client } = setup(response({ code: "UNAUTHORIZED" }, 401));
    const logout = jest.fn();
    client.setUnauthorizedHandler(logout);
    await expect(api.getCourse(101)).rejects.toMatchObject({ status: 401, code: "UNAUTHORIZED" });
    expect(logout).toHaveBeenCalledTimes(1);
});

test("other course errors do not log the user out", async () => {
    const { api, client } = setup(response({ code: "FORBIDDEN" }, 403));
    const logout = jest.fn();
    client.setUnauthorizedHandler(logout);
    await api.getCourse(101).catch(() => {});
    expect(logout).not.toHaveBeenCalled();
});

test("default course calls use the shared apiClient and the saved session at request time", async () => {
    const originalFetch = globalThis.fetch;
    const fetchImpl = jest.fn().mockResolvedValue(response(course));
    globalThis.fetch = fetchImpl;
    const logout = jest.fn();
    const removeHandler = apiClient.setUnauthorizedHandler(logout);
    try {
        saveSession({ accessToken: "first-test-token", user: { id: 1 } });
        await getCourse(101);
        saveSession({ accessToken: "second-test-token", user: { id: 1 } });
        await getCourse(101);
        expect(fetchImpl.mock.calls[0][0]).toBe("/api/v1/courses/101");
        expect(fetchImpl.mock.calls[0][1].headers.Authorization).toBe("Bearer first-test-token");
        expect(fetchImpl.mock.calls[1][1].headers.Authorization).toBe("Bearer second-test-token");

        // The same shared instance is the one AuthProvider registers logout on.
        fetchImpl.mockResolvedValue(response({ code: "UNAUTHORIZED" }, 401));
        await expect(getCourse(101)).rejects.toMatchObject({ status: 401 });
        expect(logout).toHaveBeenCalledTimes(1);
    } finally {
        removeHandler();
        globalThis.fetch = originalFetch;
    }
});

test("an expired saved session sends no token instead of a stale one", async () => {
    const originalFetch = globalThis.fetch;
    const fetchImpl = jest.fn().mockResolvedValue(response(course));
    globalThis.fetch = fetchImpl;
    try {
        saveSession({ accessToken: "expired-test-token", user: { id: 1 }, expiresIn: -1 });
        await getCourse(101);
        expect(fetchImpl.mock.calls[0][1].headers.Authorization).toBeUndefined();
    } finally {
        globalThis.fetch = originalFetch;
    }
});

// Each named export forwards to the shared-client course API (used by pages and forms).
test.each([
    ["searchCourses", [], page([course]), "/api/v1/courses?page=0&size=20"],
    ["searchCoursesPage", [], page([course]), "/api/v1/courses?page=0&size=20"],
    ["createCourse", [{ title: "New" }], course, "/api/v1/courses"],
    ["updateCourse", [101, { title: "Updated" }], course, "/api/v1/courses/101"],
    ["publishCourse", [101], course, "/api/v1/courses/101/publish"],
    ["archiveCourse", [101], course, "/api/v1/courses/101/archive"],
    ["softDeleteCourse", [101], undefined, "/api/v1/courses/101"],
    ["listCategories", [], page([category]), "/api/v1/categories?page=0&size=20"],
    ["createCategory", [{ name: "Programming" }], category, "/api/v1/categories"],
    ["updateCategory", [3, { name: "Programming" }], category, "/api/v1/categories/3"],
    ["softDeleteCategory", [3], undefined, "/api/v1/categories/3"],
])("named export %s uses the shared apiClient", async (name, args, body, url) => {
    const courseApi = await import("../services/courseApi.js");
    const originalFetch = globalThis.fetch;
    globalThis.fetch = jest.fn().mockResolvedValue(response(body, body === undefined ? 204 : 200));
    try {
        await courseApi[name](...args);
        expect(globalThis.fetch.mock.calls[0][0]).toBe(url);
    } finally {
        globalThis.fetch = originalFetch;
    }
});
