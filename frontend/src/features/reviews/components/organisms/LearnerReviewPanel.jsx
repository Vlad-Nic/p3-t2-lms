import { useEffect, useState } from "react";
import ReviewForm from "./ReviewForm.jsx";
import RatingStars from "../atoms/RatingStars.jsx";
import { createReview, getMyEnrollments, getMyReview } from "../../services/reviewApi.js";

const STATUS_MESSAGES = {
    WAITING: "Waiting for an admin to approve it.",
    PUBLISHED: "Published. It appears in the list below.",
    HIDDEN: "An admin has hidden this review.",
};

function formatDate(value) {
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? "" : date.toLocaleDateString();
}

export default function LearnerReviewPanel({
    courseId,
    loadEnrollments = getMyEnrollments,
    loadMyReview = getMyReview,
    submitReview = createReview,
    onSubmitted,
}) {
    const [state, setState] = useState({ status: "loading", enrollment: null, review: null });

    useEffect(() => {
        let current = true;
        setState({ status: "loading", enrollment: null, review: null });

        async function load() {
            let enrollment;
            try {
                const enrollments = await loadEnrollments();
                enrollment = (Array.isArray(enrollments) ? enrollments : []).find(
                    (item) => String(item.courseId) === String(courseId) && item.status !== "CANCELLED",
                ) ?? null;
            } catch {
                if (current) setState({ status: "error", enrollment: null, review: null });
                return;
            }

            let review = null;
            if (enrollment?.status === "COMPLETED") {
                try {
                    review = await loadMyReview(enrollment.id);
                } catch (error) {
                    if (error?.status !== 404) {
                        if (current) setState({ status: "reviewError", enrollment, review: null });
                        return;
                    }
                }
            }
            if (current) setState({ status: "success", enrollment, review });
        }

        load();

        return () => {
            current = false;
        };
    }, [courseId, loadEnrollments, loadMyReview]);

    if (state.status === "loading") {
        return <p role="status">Checking your enrollment...</p>;
    }

    if (state.status === "error") {
        return <p role="alert" className="m4-feedback-message m4-feedback-message--error m5-panel-note">Unable to check your enrollment for this course.</p>;
    }

    if (state.status === "reviewError") {
        return <p role="alert" className="m4-feedback-message m4-feedback-message--error m5-panel-note">Unable to check whether you already reviewed this course. Please refresh and try again.</p>;
    }

    if (!state.enrollment) {
        return <p className="m4-feedback-message m4-feedback-message--info m5-panel-note">Enroll in this course to leave a review.</p>;
    }

    if (state.enrollment.status !== "COMPLETED") {
        return <p className="m4-feedback-message m4-feedback-message--info m5-panel-note">Finish this course to leave a review.</p>;
    }

    if (state.review) {
        const { review } = state;
        return (
            <section aria-label="Your review" className="m4-card m5-section">
                <h2>Your review</h2>
                <p>You reviewed this course on {formatDate(review.createdAt)}.</p>
                <RatingStars value={review.rating} />
                {review.content && <p>{review.content}</p>}
                <p className="m5-meta">{STATUS_MESSAGES[review.moderationStatus] ?? ""}</p>
            </section>
        );
    }

    return (
        <section aria-label="Your review" className="m4-card m5-section">
            <h2>Leave a review</h2>
            <ReviewForm enrollmentId={state.enrollment.id} submitReview={submitReview} onSubmitted={onSubmitted} />
        </section>
    );
}
