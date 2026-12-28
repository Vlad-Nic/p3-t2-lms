import { courseDiscoveryApi } from "../services/courseDiscoveryApi.js";
import { apiClient } from "../../../services/apiClient.js";

jest.mock("../../../services/apiClient.js", () => ({ apiClient: { get: jest.fn() } }));

beforeEach(() => jest.resetAllMocks());

test("reads all management pages, including drafts and archived courses authorized by M2", async () => {
    const draft = { id: "a", trainerId: "trainer", status: "DRAFT" };
    const published = { id: "b", trainerId: "trainer", status: "PUBLISHED" };
    const archived = { id: "c", trainerId: "other", status: "ARCHIVED" };

    apiClient.get
        .mockResolvedValueOnce({ content: [draft, published], page: 0, totalPages: 2 })
        .mockResolvedValueOnce({ content: [published, archived], page: 1, totalPages: 2 });

    await expect(courseDiscoveryApi.getTrainerCourses()).resolves.toEqual([draft, published, archived]);
    expect(apiClient.get.mock.calls).toEqual([
        ["/courses/manage?page=0&size=100"],
        ["/courses/manage?page=1&size=100"],
    ]);
});

test("keeps learner discovery on the published-only catalogue and reads every page", async () => {
    const first = { id: "a", status: "PUBLISHED" };
    const second = { id: "b", status: "PUBLISHED" };

    apiClient.get
        .mockResolvedValueOnce({ content: [first], page: 0, totalPages: 2 })
        .mockResolvedValueOnce({ content: [second], page: 1, totalPages: 2 });

    await expect(courseDiscoveryApi.getPublishedCourses()).resolves.toEqual([first, second]);
    expect(apiClient.get.mock.calls).toEqual([
        ["/courses?page=0&size=100"],
        ["/courses?page=1&size=100"],
    ]);
});

test("returns an empty management catalogue without requesting additional pages", async () => {
    apiClient.get.mockResolvedValueOnce({ content: [], page: 0, totalPages: 0 });

    await expect(courseDiscoveryApi.getTrainerCourses()).resolves.toEqual([]);
    expect(apiClient.get).toHaveBeenCalledTimes(1);
});

test.each(["getPublishedCourses", "getTrainerCourses"])("%s rejects malformed catalogue pages", async (method) => {
    apiClient.get.mockResolvedValue({});

    await expect(courseDiscoveryApi[method]()).rejects.toThrow("Invalid course catalogue response");
});

test("propagates management API errors without falling back to the published catalogue", async () => {
    const error = Object.assign(new Error("Forbidden"), { status: 403 });
    apiClient.get.mockRejectedValueOnce(error);

    await expect(courseDiscoveryApi.getTrainerCourses()).rejects.toBe(error);
    expect(apiClient.get.mock.calls).toEqual([["/courses/manage?page=0&size=100"]]);
});
