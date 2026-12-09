import { apiClient } from "../../../services/apiClient.js";

export const courseDiscoveryApi = {
    getTrainerCourses: () => apiClient.get("/trainer/assessment-courses"),
};
