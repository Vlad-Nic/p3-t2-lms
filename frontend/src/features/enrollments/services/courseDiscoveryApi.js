import { apiClient } from "../../../services/apiClient.js";

async function loadCoursePages(path) {
    const courses = new Map();
    for (let page = 0; ; page++) {
        const response = await apiClient.get(`${path}?page=${page}&size=100`);
        if (!Array.isArray(response?.content) || response.page !== page ||
            !Number.isInteger(response.totalPages) || response.totalPages < 0) {
            throw new Error("Invalid course catalogue response");
        }
        for (const course of response.content) courses.set(course.id, course);
        if (page + 1 >= response.totalPages) return [...courses.values()];
    }
}

export const courseDiscoveryApi = {
    async getPublishedCourses() {
        return loadCoursePages("/courses");
    },
    async getTrainerCourses() {
        // M2 authorizes the management catalogue: trainers receive their own
        // courses, admins receive all courses, including drafts and archived.
        return loadCoursePages("/courses/manage");
    }
};
