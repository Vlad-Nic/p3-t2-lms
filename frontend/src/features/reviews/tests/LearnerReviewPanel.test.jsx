import { fireEvent, render, screen } from "@testing-library/react";
import LearnerReviewPanel from "../components/organisms/LearnerReviewPanel.jsx";

function load(enrollments) {
    return jest.fn().mockResolvedValue(enrollments);
}

const noReview = () => Promise.reject({ status: 404 });

test("shows the review form for a completed enrollment in this course", async () => {
    const submitReview = jest.fn().mockResolvedValue({ id: 1 });
    const onSubmitted = jest.fn();
    render(
        <LearnerReviewPanel
            courseId="5"
            loadEnrollments={load([{ id: 40, courseId: 5, status: "COMPLETED" }])}
            loadMyReview={noReview}
            submitReview={submitReview}
            onSubmitted={onSubmitted}
        />,
    );

    expect(await screen.findByRole("form", { name: "Leave a review" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("radio", { name: "5 stars" }));
    fireEvent.click(screen.getByRole("button", { name: "Submit review" }));

    await screen.findByText("Thanks! Your review is posted.");
    expect(submitReview).toHaveBeenCalledWith(40, { rating: 5, comment: null });
    expect(onSubmitted).toHaveBeenCalled();
});

test("asks the learner to finish a confirmed enrollment first", async () => {
    render(<LearnerReviewPanel courseId={5} loadEnrollments={load([{ id: 40, courseId: 5, status: "CONFIRMED" }])} />);

    expect(await screen.findByText("Finish this course to leave a review.")).toBeInTheDocument();
    expect(screen.queryByRole("form")).not.toBeInTheDocument();
});

test("asks the learner to enroll when there is no enrollment for this course", async () => {
    render(<LearnerReviewPanel courseId={5} loadEnrollments={load([{ id: 41, courseId: 9, status: "COMPLETED" }])} />);

    expect(await screen.findByText("Enroll in this course to leave a review.")).toBeInTheDocument();
});

test("ignores cancelled enrollments", async () => {
    render(<LearnerReviewPanel courseId={5} loadEnrollments={load([{ id: 40, courseId: 5, status: "CANCELLED" }])} />);

    expect(await screen.findByText("Enroll in this course to leave a review.")).toBeInTheDocument();
});

test("shows loading, then an error when enrollments cannot be loaded", async () => {
    render(<LearnerReviewPanel courseId={5} loadEnrollments={jest.fn().mockRejectedValue(new Error("down"))} />);

    expect(screen.getByRole("status")).toHaveTextContent("Checking your enrollment...");
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to check your enrollment");
});

test("shows the learner's existing review instead of the form after a refresh", async () => {
    const loadMyReview = jest.fn().mockResolvedValue({
        id: 3, rating: 4, comment: "Clear lessons", moderationStatus: "VISIBLE", createdAt: "2026-12-05T10:00:00Z",
    });
    render(
        <LearnerReviewPanel
            courseId={5}
            loadEnrollments={load([{ id: 40, courseId: 5, status: "COMPLETED" }])}
            loadMyReview={loadMyReview}
        />,
    );

    expect(await screen.findByRole("heading", { name: "Your review" })).toBeInTheDocument();
    expect(screen.getByText("Clear lessons")).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "4.0 out of 5 stars" })).toBeInTheDocument();
    expect(screen.getByText("Posted. It appears in the list below.")).toBeInTheDocument();
    expect(screen.queryByRole("form")).not.toBeInTheDocument();
    expect(loadMyReview).toHaveBeenCalledWith(40);
});

test.each([
    ["VISIBLE", "Posted. It appears in the list below."],
    ["HIDDEN", "An admin has hidden this review, so other learners can't see it."],
])("describes a %s review", async (moderationStatus, message) => {
    render(
        <LearnerReviewPanel
            courseId={5}
            loadEnrollments={load([{ id: 40, courseId: 5, status: "COMPLETED" }])}
            loadMyReview={jest.fn().mockResolvedValue({ id: 3, rating: 5, comment: null, moderationStatus, createdAt: "2026-12-05T10:00:00Z" })}
        />,
    );

    expect(await screen.findByText(message)).toBeInTheDocument();
});

test("does not look up a review for an enrollment that is not completed", async () => {
    const loadMyReview = jest.fn();
    render(<LearnerReviewPanel courseId={5} loadEnrollments={load([{ id: 40, courseId: 5, status: "CONFIRMED" }])} loadMyReview={loadMyReview} />);

    expect(await screen.findByText("Finish this course to leave a review.")).toBeInTheDocument();
    expect(loadMyReview).not.toHaveBeenCalled();
});

test("shows the form when the learner has no review yet (404)", async () => {
    const loadMyReview = jest.fn().mockRejectedValue(Object.assign(new Error("Not found"), { status: 404 }));
    render(<LearnerReviewPanel courseId={5} loadEnrollments={load([{ id: 40, courseId: 5, status: "COMPLETED" }])} loadMyReview={loadMyReview} />);

    expect(await screen.findByRole("form", { name: "Leave a review" })).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
});

test.each([
    ["a server error", Object.assign(new Error("Server error"), { status: 500 })],
    ["a forbidden response", Object.assign(new Error("Forbidden"), { status: 403 })],
    ["a network failure", new TypeError("Failed to fetch")],
])("shows an error instead of the form after %s while checking for an existing review", async (_label, error) => {
    render(
        <LearnerReviewPanel
            courseId={5}
            loadEnrollments={load([{ id: 40, courseId: 5, status: "COMPLETED" }])}
            loadMyReview={jest.fn().mockRejectedValue(error)}
        />,
    );

    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to check whether you already reviewed this course");
    expect(screen.queryByRole("form")).not.toBeInTheDocument();
});
