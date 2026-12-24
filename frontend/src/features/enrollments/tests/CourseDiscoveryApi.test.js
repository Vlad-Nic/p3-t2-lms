import { courseDiscoveryApi } from "../services/courseDiscoveryApi.js";
import { apiClient } from "../../../services/apiClient.js";
jest.mock("../../../services/apiClient.js", () => ({ apiClient: { get: jest.fn() } }));
beforeEach(() => jest.resetAllMocks());
test("reads all catalogue pages and filters by the authenticated trainer", async () => {
 const owned = {id:"a",trainerId:"trainer"};
 apiClient.get.mockResolvedValueOnce({id:"trainer",roles:["TRAINER"]})
 .mockResolvedValueOnce({content:[owned],page:0,totalPages:2})
 .mockResolvedValueOnce({content:[{id:"b",trainerId:"other"}],page:1,totalPages:2});
 await expect(courseDiscoveryApi.getTrainerCourses()).resolves.toEqual([owned]);
 expect(apiClient.get.mock.calls).toEqual([["/users/me"],["/courses?page=0&size=100"],["/courses?page=1&size=100"]]);
});
test("rejects malformed catalogue pages", async () => {
 apiClient.get.mockResolvedValue({});
 await expect(courseDiscoveryApi.getPublishedCourses()).rejects.toThrow("Invalid course catalogue response");
});
