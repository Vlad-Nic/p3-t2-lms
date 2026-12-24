import { apiClient } from "../../../services/apiClient.js";

// Preserve the UI's id/date fields without coercing UUIDs or changing the saga status.
export function normalizeEnrollment(value) {
    if (!value || typeof value.enrollmentId !== "string" || !value.enrollmentId ||
        !["PENDING", "CONFIRMED", "REJECTED", "COMPLETED", "CANCELLED"].includes(value.status)) {
        throw new Error("Invalid enrollment response");
    }
    return { ...value, id: value.enrollmentId, enrolledAt: value.decidedAt ?? value.requestedAt };
}

export const enrollmentApi = {
    async enroll(courseId) {
        return normalizeEnrollment(await apiClient.post(`/courses/${courseId}/enrollments`));
    },
    async getEnrollments() {
        return (await apiClient.get("/enrollments")).map(normalizeEnrollment);
    },
    async getEnrollment(id) {
        return normalizeEnrollment(await apiClient.get(`/enrollments/${id}`));
    }
};
