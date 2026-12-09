import { apiClient } from "../../../services/apiClient.js";

export function getCourseReviews(courseId, client = apiClient) {
    return client.get(`/courses/${courseId}/reviews`);
}

export function getCourseRating(courseId, client = apiClient) {
    return client.get(`/courses/${courseId}/rating`);
}

export function createReview(enrollmentId, { rating, content }, client = apiClient) {
    return client.post(`/enrollments/${enrollmentId}/reviews`, { rating, content });
}

export function getModerationQueue(client = apiClient) {
    return client.get("/reviews/moderation-queue");
}

export function moderateReview(reviewId, status, client = apiClient) {
    return client.patch(`/reviews/${reviewId}/moderation`, { status });
}

export function getMyReview(enrollmentId, client = apiClient) {
    return client.get(`/enrollments/${enrollmentId}/review`);
}

export function getMyEnrollments(client = apiClient) {
    return client.get("/enrollments");
}
