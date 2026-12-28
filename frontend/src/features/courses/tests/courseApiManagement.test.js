// Step 20: the extra management calls in courseApi.js, tested through the real
// shared apiClient with a fake fetch (same approach as courseApi.test.js).
import { createCourseApi } from "../services/courseApi.js";
import { createApiClient } from "../../../services/apiClient.js";

const course = { id: 101, title: "Java Basics", description: "Java fundamentals." };
function response(body, status = 200) {
    return { ok: status >= 200 && status < 300, status, json: jest.fn().mockResolvedValue(body) };
}
function setup(result = response(course)) {
    const fetchImpl = jest.fn().mockResolvedValue(result);
    const client = createApiClient({ baseUrl: "/api/v1", fetchImpl, getToken: () => "t" });
    return { api: createCourseApi({ client }), fetchImpl };
}

test("lists manageable courses with page and size", async () => {
    const page = { content: [course], page: 0, size: 20, totalElements: 1, totalPages: 1 };
    const { api, fetchImpl } = setup(response(page));
    await expect(api.listManageableCourses()).resolves.toEqual({ items: [course], page: 0, size: 20, totalElements: 1, totalPages: 1 });
    expect(fetchImpl.mock.calls[0][0]).toBe("/api/v1/courses/manage?page=0&size=20");
});

test.each([
    ["addObjective", [101, "Write a loop"], "/courses/101/objectives", "POST", { text: "Write a loop" }],
    ["addPrerequisite", [101, "7"], "/courses/101/prerequisites", "POST", { prerequisiteId: 7 }],
    ["assignTrainer", [101, "5"], "/courses/101/trainer", "PUT", { trainerId: 5 }],
])("%s sends the expected request and returns the updated course", async (name, args, path, method, body) => {
    const { api, fetchImpl } = setup();
    await expect(api[name](...args)).resolves.toEqual(course);
    const [url, options] = fetchImpl.mock.calls[0];
    expect(url).toBe(`/api/v1${path}`);
    expect(options.method).toBe(method);
    expect(JSON.parse(options.body)).toEqual(body);
});

test.each([
    ["removeObjective", "/courses/101/objectives/9"],
    ["removePrerequisite", "/courses/101/prerequisites/9"],
])("%s sends DELETE and accepts 204", async (name, path) => {
    const { api, fetchImpl } = setup(response(undefined, 204));
    await expect(api[name](101, 9)).resolves.toBeUndefined();
    expect(fetchImpl.mock.calls[0][0]).toBe(`/api/v1${path}`);
    expect(fetchImpl.mock.calls[0][1].method).toBe("DELETE");
});

test("rejects a bad id before sending anything", async () => {
    const { api, fetchImpl } = setup();
    // Like getCourse, the id check runs before the request is even started.
    expect(() => api.removeObjective(101, "abc")).toThrow(expect.objectContaining({ code: "INVALID_ID" }));
    expect(() => api.assignTrainer(101, -1)).toThrow(expect.objectContaining({ code: "INVALID_ID" }));
    expect(fetchImpl).not.toHaveBeenCalled();
});
