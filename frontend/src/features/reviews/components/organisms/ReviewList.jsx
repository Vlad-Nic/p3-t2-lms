import { useEffect, useRef, useState } from "react";
import Button from "../../../../components/atoms/Button.jsx";
import RatingStars from "../atoms/RatingStars.jsx";
import { getCourseReviews } from "../../services/reviewApi.js";

function formatDate(value) {
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? "" : date.toLocaleDateString();
}

export default function ReviewList({ courseId, loadReviews = getCourseReviews, refreshKey = 0 }) {
    const [state, setState] = useState({ status: "loading", reviews: [], page: 0, totalPages: 0 });
    const [loadingMore, setLoadingMore] = useState(false);
    const [moreError, setMoreError] = useState(false);
    const generation = useRef(0);

    useEffect(() => {
        const current = ++generation.current;
        setState({ status: "loading", reviews: [], page: 0, totalPages: 0 });
        setMoreError(false);

        loadReviews(courseId, { page: 0 })
            .then((page) => {
                if (current === generation.current) {
                    setState({ status: "success", reviews: page.content, page: 0, totalPages: page.totalPages });
                }
            })
            .catch(() => {
                if (current === generation.current) {
                    setState({ status: "error", reviews: [], page: 0, totalPages: 0 });
                }
            });

        return () => {
            generation.current += 1;
        };
    }, [courseId, loadReviews, refreshKey]);

    async function handleLoadMore() {
        const current = generation.current;
        const next = state.page + 1;
        setLoadingMore(true);
        setMoreError(false);
        try {
            const page = await loadReviews(courseId, { page: next });
            if (current !== generation.current) return;
            setState((previous) => {
                const seen = new Set(previous.reviews.map((review) => review.id));
                return {
                    ...previous,
                    reviews: [...previous.reviews, ...page.content.filter((review) => !seen.has(review.id))],
                    page: next,
                    totalPages: page.totalPages,
                };
            });
        } catch {
            if (current === generation.current) setMoreError(true);
        } finally {
            if (current === generation.current) setLoadingMore(false);
        }
    }

    if (state.status === "loading") {
        return <p role="status">Loading reviews...</p>;
    }

    if (state.status === "error") {
        return <p role="alert">Unable to load reviews.</p>;
    }

    if (state.reviews.length === 0) {
        return <p>No reviews yet. Be the first to share your experience.</p>;
    }

    const hasMore = state.page + 1 < state.totalPages;

    return (
        <>
            <ul aria-label="Course reviews" className="review-list">
                {state.reviews.map((review) => (
                    <li key={review.id} className="m4-card">
                        <RatingStars value={review.rating} />
                        {review.comment && <p>{review.comment}</p>}
                        <small className="m5-meta">{formatDate(review.createdAt)}</small>
                    </li>
                ))}
            </ul>
            {moreError && (
                <p role="alert" className="m4-feedback-message m4-feedback-message--error">
                    Unable to load more reviews. Please try again.
                </p>
            )}
            {hasMore && (
                <Button className="m4-button-secondary m5-load-more" disabled={loadingMore} onClick={handleLoadMore}>
                    {loadingMore ? "Loading..." : "Show more reviews"}
                </Button>
            )}
        </>
    );
}
