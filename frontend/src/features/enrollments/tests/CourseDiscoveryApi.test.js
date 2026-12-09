import { courseDiscoveryApi } from "../services/courseDiscoveryApi.js";
import { apiClient } from "../../../services/apiClient.js";
jest.mock("../../../services/apiClient.js", () => ({ apiClient: { get: jest.fn() } }));
test("retrieves assigned trainer courses using the existing backend endpoint", async () => {
    apiClient.get.mockResolvedValueOnce([{ id: 5 }]);
    await expect(courseDiscoveryApi.getTrainerCourses()).resolves.toEqual([{ id: 5 }]);
    expect(apiClient.get).toHaveBeenLastCalledWith("/trainer/assessment-courses");
});
