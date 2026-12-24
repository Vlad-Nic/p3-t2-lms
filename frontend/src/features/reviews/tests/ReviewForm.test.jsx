import { fireEvent, render, screen } from "@testing-library/react";
import ReviewForm from "../components/organisms/ReviewForm.jsx";

function apiError(status, code) {
    return Object.assign(new Error("failed"), { status, code });
}

function fillAndSubmit({ stars, text } = {}) {
    if (stars) fireEvent.click(screen.getByRole("radio", { name: stars === 1 ? "1 star" : `${stars} stars` }));
    if (text !== undefined) fireEvent.change(screen.getByLabelText(/Your review/), { target: { value: text } });
    fireEvent.click(screen.getByRole("button", { name: "Submit review" }));
}

test("submits the rating and text, then shows the pending-approval message", async () => {
    const review = { id: 1, rating: 4, comment: "Solid course" };
    const submitReview = jest.fn().mockResolvedValue(review);
    const onSubmitted = jest.fn();
    render(<ReviewForm enrollmentId={12} submitReview={submitReview} onSubmitted={onSubmitted} />);

    fillAndSubmit({ stars: 4, text: "  Solid course  " });

    expect(await screen.findByRole("status")).toHaveTextContent("Thanks! Your review is posted.");
    expect(submitReview).toHaveBeenCalledWith(12, { rating: 4, comment: "Solid course" });
    expect(onSubmitted).toHaveBeenCalledWith(review);
});

test("sends a null comment when the text is left empty", async () => {
    const submitReview = jest.fn().mockResolvedValue({ id: 1 });
    render(<ReviewForm enrollmentId={12} submitReview={submitReview} />);

    fillAndSubmit({ stars: 5 });

    await screen.findByRole("status");
    expect(submitReview).toHaveBeenCalledWith(12, { rating: 5, comment: null });
});

test("asks for a rating before submitting", () => {
    const submitReview = jest.fn();
    render(<ReviewForm enrollmentId={12} submitReview={submitReview} />);

    fillAndSubmit({ text: "No stars" });

    expect(screen.getByRole("alert")).toHaveTextContent("Please choose a rating.");
    expect(submitReview).not.toHaveBeenCalled();
});

test("disables the form while submitting", () => {
    render(<ReviewForm enrollmentId={12} submitReview={() => new Promise(() => {})} />);

    fillAndSubmit({ stars: 3 });

    expect(screen.getByRole("button", { name: "Submitting..." })).toBeDisabled();
});

test.each([
    [409, "REVIEW_DUPLICATE", "You have already reviewed this course."],
    [403, "REVIEW_NOT_ALLOWED", "You can review this course once you have completed it."],
    [403, "FORBIDDEN", "You can only review your own enrollments."],
    [404, "NOT_FOUND", "We couldn't find that enrollment."],
    [400, "VALIDATION_FAILED", "Please choose a rating from 1 to 5"],
    [401, "UNAUTHORIZED", "Please sign in again"],
    [500, "INTERNAL_ERROR", "Unable to submit your review. Please try again."],
])("shows a friendly message for %i %s", async (status, code, message) => {
    const submitReview = jest.fn().mockRejectedValue(apiError(status, code));
    render(<ReviewForm enrollmentId={12} submitReview={submitReview} />);

    fillAndSubmit({ stars: 2 });

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    expect(screen.getByRole("button", { name: "Submit review" })).toBeEnabled();
});
