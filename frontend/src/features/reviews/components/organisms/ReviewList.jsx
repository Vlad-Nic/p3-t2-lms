import { useEffect, useState } from "react";
import RatingStars from "../atoms/RatingStars.jsx";
import { getCourseReviews } from "../../services/reviewApi.js";

function formatDate(value) {
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? "" : date.toLocaleDateString();
}

export default function ReviewList({ courseId, loadReviews = getCourseReviews, refreshKey = 0 }) {
    const [state, setState] = useState({ status: "loading", reviews: [] });

    useEffect(() => {
        let current = true;
        setState({ status: "loading", reviews: [] });

        loadReviews(courseId)
            .then((reviews) => {
                if (current) setState({ status: "success", reviews: Array.isArray(reviews) ? reviews : [] });
            })
            .catch(() => {
                if (current) setState({ status: "error", reviews: [] });
            });

        return () => {
            current = false;
        };
    }, [courseId, loadReviews, refreshKey]);

    if (state.status === "loading") {
        return <p role="status">Loading reviews...</p>;
    }

    if (state.status === "error") {
        return <p role="alert">Unable to load reviews.</p>;
    }

    if (state.reviews.length === 0) {
        return <p>No reviews yet. Be the first to share your experience.</p>;
    }

    return (
        <ul aria-label="Course reviews" className="review-list">
            {state.reviews.map((review) => (
                <li key={review.id} className="m4-card">
                    <RatingStars value={review.rating} />
                    {review.content && <p>{review.content}</p>}
                    <small className="m5-meta">{formatDate(review.createdAt)}</small>
                </li>
            ))}
        </ul>
    );
}
