import { useState } from "react";
import Button from "../../../../components/atoms/Button.jsx";
import RatingInput from "../molecules/RatingInput.jsx";
import { createReview } from "../../services/reviewApi.js";

const MAX_LENGTH = 2000;

function messageFor(error) {
    switch (error?.status) {
        case 400:
            return "Please choose a rating from 1 to 5 and keep your review under 2000 characters.";
        case 401:
            return "Please sign in again to leave a review.";
        case 403:
            return error?.code === "REVIEW_NOT_ALLOWED"
                ? "You can review this course once you have completed it."
                : "You can only review your own enrollments.";
        case 404:
            return "We couldn't find that enrollment.";
        case 409:
            return "You have already reviewed this course.";
        default:
            return "Unable to submit your review. Please try again.";
    }
}

export default function ReviewForm({ enrollmentId, submitReview = createReview, onSubmitted }) {
    const [rating, setRating] = useState(null);
    const [content, setContent] = useState("");
    const [status, setStatus] = useState({ state: "idle", message: "" });

    async function handleSubmit(event) {
        event.preventDefault();
        if (!rating) {
            setStatus({ state: "error", message: "Please choose a rating." });
            return;
        }

        setStatus({ state: "submitting", message: "" });
        try {
            const trimmed = content.trim();
            const review = await submitReview(enrollmentId, { rating, content: trimmed === "" ? null : trimmed });
            setStatus({
                state: "submitted",
                message: "Thanks! Your review will appear once an admin approves it.",
            });
            onSubmitted?.(review);
        } catch (error) {
            setStatus({ state: "error", message: messageFor(error) });
        }
    }

    if (status.state === "submitted") {
        return <p role="status" className="m4-feedback-message m4-feedback-message--success">{status.message}</p>;
    }

    const submitting = status.state === "submitting";

    return (
        <form className="review-form" aria-label="Leave a review" onSubmit={handleSubmit} noValidate>
            <RatingInput value={rating} onChange={setRating} disabled={submitting} />

            <label htmlFor="review-content" className="m5-label">Your review (optional)</label>
            <textarea
                id="review-content"
                className="m5-textarea"
                value={content}
                maxLength={MAX_LENGTH}
                rows={4}
                disabled={submitting}
                onChange={(event) => setContent(event.target.value)}
            />
            <small className="m5-counter">{content.length}/{MAX_LENGTH}</small>

            {status.state === "error" && (
                <p role="alert" className="m4-feedback-message m4-feedback-message--error">{status.message}</p>
            )}

            <Button type="submit" className="m4-button-primary" disabled={submitting}>
                {submitting ? "Submitting..." : "Submit review"}
            </Button>
        </form>
    );
}
