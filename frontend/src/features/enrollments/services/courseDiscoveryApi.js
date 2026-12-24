import { apiClient } from "../../../services/apiClient.js";

export const courseDiscoveryApi = {
    async getPublishedCourses() {
        const courses = new Map();
        for (let page = 0; ; page++) {
            const response = await apiClient.get(`/courses?page=${page}&size=100`);
            if (!Array.isArray(response?.content) || response.page !== page ||
                !Number.isInteger(response.totalPages) || response.totalPages < 0) {
                throw new Error("Invalid course catalogue response");
            }
            for (const course of response.content) courses.set(course.id, course);
            if (page + 1 >= response.totalPages) return [...courses.values()];
        }
    },
    async getTrainerCourses() {
        const user = await apiClient.get("/users/me");
        const courses = await this.getPublishedCourses();
        return user.roles.includes("ADMIN") ? courses : courses.filter(c => c.trainerId === user.id);
    }
};
