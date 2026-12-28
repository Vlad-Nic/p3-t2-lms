import { apiClient } from "../../../services/apiClient.js";
import { normalizeEnrollment } from "../../enrollments/services/enrollmentApi.js";

export const REVIEW_PAGE_SIZE = 10;

function requirePage(page) {
    if (!page || !Array.isArray(page.content) || !Number.isSafeInteger(page.totalPages)) {
        throw new Error("Expected a page of reviews");
    }
    return page;
}

export async function getCourseReviews(courseId, { page = 0, size = REVIEW_PAGE_SIZE } = {}, client = apiClient) {
    return requirePage(await client.get(`/courses/${encodeURIComponent(courseId)}/reviews?page=${page}&size=${size}`));
}

export function getCourseRating(courseId, client = apiClient) {
    return client.get(`/courses/${encodeURIComponent(courseId)}/rating`);
}

export function createReview(enrollmentId, { rating, comment }, client = apiClient) {
    return client.post(`/enrollments/${encodeURIComponent(enrollmentId)}/reviews`, { rating, comment });
}

export async function getReviewsForModeration({ status = "", page = 0, size = REVIEW_PAGE_SIZE } = {}, client = apiClient) {
    const filter = status ? `status=${status}&` : "";
    return requirePage(await client.get(`/admin/reviews?${filter}page=${page}&size=${size}`));
}

export function moderateReview(reviewId, status, client = apiClient) {
    return client.patch(`/admin/reviews/${encodeURIComponent(reviewId)}/moderation`, { status });
}

export function getMyReview(enrollmentId, client = apiClient) {
    return client.get(`/enrollments/${encodeURIComponent(enrollmentId)}/review`);
}

export async function getMyEnrollments(client = apiClient) {
    const enrollments = await client.get("/enrollments");
    if (!Array.isArray(enrollments)) {
        throw new Error("Expected a list of enrollments");
    }
    return enrollments.map(normalizeEnrollment);
}

export async function getCourseTitle(courseId, client = apiClient) {
    const course = await client.get(`/courses/${encodeURIComponent(courseId)}`);
    return typeof course?.title === "string" && course.title ? course.title : null;
}
