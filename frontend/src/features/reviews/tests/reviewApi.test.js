import {
    createReview,
    getCourseRating,
    getCourseReviews,
    getCourseTitle,
    getMyEnrollments,
    getMyReview,
    getReviewsForModeration,
    moderateReview,
} from "../services/reviewApi.js";

const courseId = "c0ffee00-1111-4222-8333-444455556666";
const page = { content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 };

function fakeClient(result = page) {
    return {
        get: jest.fn().mockResolvedValue(result),
        post: jest.fn().mockResolvedValue("post-result"),
        patch: jest.fn().mockResolvedValue("patch-result"),
    };
}

test("getCourseReviews asks for the first page of 10 by default", async () => {
    const client = fakeClient();
    await expect(getCourseReviews(courseId, undefined, client)).resolves.toBe(page);
    expect(client.get).toHaveBeenCalledWith(`/courses/${courseId}/reviews?page=0&size=10`);
});

test("getCourseReviews asks for a later page", async () => {
    const client = fakeClient();
    await getCourseReviews(courseId, { page: 2 }, client);
    expect(client.get).toHaveBeenCalledWith(`/courses/${courseId}/reviews?page=2&size=10`);
});

test.each([
    ["a plain array", []],
    ["a page without content", { totalPages: 1 }],
    ["nothing", null],
])("getCourseReviews rejects %s", async (_label, body) => {
    await expect(getCourseReviews(courseId, undefined, fakeClient(body))).rejects.toThrow("Expected a page of reviews");
});

test("getCourseRating calls the course rating endpoint", async () => {
    const client = fakeClient("rating");
    await expect(getCourseRating(courseId, client)).resolves.toBe("rating");
    expect(client.get).toHaveBeenCalledWith(`/courses/${courseId}/rating`);
});

test("createReview posts the rating and comment to the enrollment", async () => {
    const client = fakeClient();
    await expect(createReview("e1", { rating: 5, comment: "Great" }, client)).resolves.toBe("post-result");
    expect(client.post).toHaveBeenCalledWith("/enrollments/e1/reviews", { rating: 5, comment: "Great" });
});

test("getReviewsForModeration lists every review by default", async () => {
    const client = fakeClient();
    await expect(getReviewsForModeration(undefined, client)).resolves.toBe(page);
    expect(client.get).toHaveBeenCalledWith("/admin/reviews?page=0&size=10");
});

test("getReviewsForModeration filters by status and page", async () => {
    const client = fakeClient();
    await getReviewsForModeration({ status: "HIDDEN", page: 3 }, client);
    expect(client.get).toHaveBeenCalledWith("/admin/reviews?status=HIDDEN&page=3&size=10");
});

test("moderateReview patches the admin moderation endpoint", async () => {
    const client = fakeClient();
    await expect(moderateReview("r9", "HIDDEN", client)).resolves.toBe("patch-result");
    expect(client.patch).toHaveBeenCalledWith("/admin/reviews/r9/moderation", { status: "HIDDEN" });
});

test("getMyEnrollments returns enrollments with id taken from enrollmentId", async () => {
    const client = fakeClient([{ enrollmentId: "e1", courseId, learnerId: "l1", status: "COMPLETED", requestedAt: "2026-12-01T10:00:00Z" }]);
    const enrollments = await getMyEnrollments(client);
    expect(client.get).toHaveBeenCalledWith("/enrollments");
    expect(enrollments[0]).toMatchObject({ id: "e1", enrollmentId: "e1", courseId, status: "COMPLETED" });
});

test("getMyEnrollments rejects a response that is not a list", async () => {
    await expect(getMyEnrollments(fakeClient({}))).rejects.toThrow("Expected a list of enrollments");
});

test("getMyReview calls the learner's own review endpoint for an enrollment", async () => {
    const client = fakeClient("review");
    await expect(getMyReview("e40", client)).resolves.toBe("review");
    expect(client.get).toHaveBeenCalledWith("/enrollments/e40/review");
});

test("getCourseTitle returns the course title", async () => {
    const client = fakeClient({ id: courseId, title: "Java Basics" });
    await expect(getCourseTitle(courseId, client)).resolves.toBe("Java Basics");
    expect(client.get).toHaveBeenCalledWith(`/courses/${courseId}`);
});

test("getCourseTitle returns null when the course has no title", async () => {
    await expect(getCourseTitle(courseId, fakeClient({ id: courseId }))).resolves.toBeNull();
});
