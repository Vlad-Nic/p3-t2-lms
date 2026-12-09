import {
    createReview,
    getCourseRating,
    getCourseReviews,
    getModerationQueue,
    getMyEnrollments,
    getMyReview,
    moderateReview,
} from "../services/reviewApi.js";

function fakeClient() {
    return {
        get: jest.fn().mockResolvedValue("get-result"),
        post: jest.fn().mockResolvedValue("post-result"),
        patch: jest.fn().mockResolvedValue("patch-result"),
    };
}

test("getCourseReviews calls the course reviews endpoint", async () => {
    const client = fakeClient();
    await expect(getCourseReviews(7, client)).resolves.toBe("get-result");
    expect(client.get).toHaveBeenCalledWith("/courses/7/reviews");
});

test("getCourseRating calls the course rating endpoint", async () => {
    const client = fakeClient();
    await getCourseRating(7, client);
    expect(client.get).toHaveBeenCalledWith("/courses/7/rating");
});

test("createReview posts rating and content to the enrollment", async () => {
    const client = fakeClient();
    await expect(createReview(3, { rating: 5, content: "Great" }, client)).resolves.toBe("post-result");
    expect(client.post).toHaveBeenCalledWith("/enrollments/3/reviews", { rating: 5, content: "Great" });
});

test("getModerationQueue calls the admin queue endpoint", async () => {
    const client = fakeClient();
    await getModerationQueue(client);
    expect(client.get).toHaveBeenCalledWith("/reviews/moderation-queue");
});

test("moderateReview patches the review status", async () => {
    const client = fakeClient();
    await expect(moderateReview(9, "PUBLISHED", client)).resolves.toBe("patch-result");
    expect(client.patch).toHaveBeenCalledWith("/reviews/9/moderation", { status: "PUBLISHED" });
});

test("getMyEnrollments calls the learner's enrollments endpoint", async () => {
    const client = fakeClient();
    await getMyEnrollments(client);
    expect(client.get).toHaveBeenCalledWith("/enrollments");
});

test("getMyReview calls the learner's own review endpoint for an enrollment", async () => {
    const client = fakeClient();
    await expect(getMyReview(40, client)).resolves.toBe("get-result");
    expect(client.get).toHaveBeenCalledWith("/enrollments/40/review");
});
