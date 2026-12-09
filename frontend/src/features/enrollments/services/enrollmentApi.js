import { apiClient } from "../../../services/apiClient.js";

export const enrollmentApi = {

    enroll(courseId) {
        return apiClient.post(
            `/courses/${courseId}/enrollments`
        );
    },

    getEnrollments() {
        return apiClient.get("/enrollments");
    },

    getEnrollment(enrollmentId) {
        return apiClient.get(
            `/enrollments/${enrollmentId}`
        );
    },

    cancelEnrollment(enrollmentId) {
        return apiClient.delete(
            `/enrollments/${enrollmentId}`
        );
    }
};