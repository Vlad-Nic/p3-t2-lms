import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import CourseReviewsPage from "../pages/CourseReviewsPage.jsx";

function loaders(overrides = {}) {
    return {
        loadRating: jest.fn().mockResolvedValue({ courseId: 5, averageRating: 4, reviewCount: 1 }),
        loadReviews: jest.fn().mockResolvedValue({
            content: [{ id: 1, rating: 4, comment: "Good", createdAt: "2026-12-01T10:00:00Z" }],
            page: 0, size: 10, totalElements: 1, totalPages: 1,
        }),
        loadEnrollments: jest.fn().mockResolvedValue([{ id: 40, courseId: 5, status: "COMPLETED" }]),
        loadMyReview: jest.fn().mockRejectedValue({ status: 404 }),
        submitReview: jest.fn().mockResolvedValue({ id: 2 }),
        ...overrides,
    };
}

test("shows the rating and reviews for everyone", async () => {
    const props = loaders();
    render(<CourseReviewsPage courseId="5" {...props} />);

    expect(screen.getByRole("heading", { level: 1, name: "Course reviews" })).toBeInTheDocument();
    expect(await screen.findByText(/4\.0 \(1 review\)/)).toBeInTheDocument();
    expect(await screen.findByText("Good")).toBeInTheDocument();
    expect(screen.queryByRole("form")).not.toBeInTheDocument();
    expect(props.loadEnrollments).not.toHaveBeenCalled();
});

test("lets a learner with a completed enrollment review, then refreshes rating and reviews", async () => {
    const props = loaders();
    render(<CourseReviewsPage courseId="5" isLearner {...props} />);

    await screen.findByRole("form", { name: "Leave a review" });
    fireEvent.click(screen.getByRole("radio", { name: "4 stars" }));
    fireEvent.click(screen.getByRole("button", { name: "Submit review" }));

    await screen.findByText("Thanks! Your review is posted.");
    await waitFor(() => expect(props.loadRating).toHaveBeenCalledTimes(2));
    expect(props.loadReviews).toHaveBeenCalledTimes(2);
});
