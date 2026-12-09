import { useEffect, useState } from "react";
import RatingStars from "../atoms/RatingStars.jsx";
import { getCourseRating } from "../../services/reviewApi.js";

export default function CourseRatingSummary({ courseId, loadRating = getCourseRating, refreshKey = 0, quiet = false }) {
    const [state, setState] = useState({ status: "loading", rating: null });

    useEffect(() => {
        let current = true;
        setState({ status: "loading", rating: null });

        loadRating(courseId)
            .then((rating) => {
                if (current) setState({ status: "success", rating });
            })
            .catch(() => {
                if (current) setState({ status: "error", rating: null });
            });

        return () => {
            current = false;
        };
    }, [courseId, loadRating, refreshKey]);

    if (state.status !== "success" && quiet) {
        return null;
    }

    if (state.status === "loading") {
        return <p role="status">Loading rating...</p>;
    }

    if (state.status === "error") {
        return <p role="alert">Unable to load the course rating.</p>;
    }

    const { averageRating, reviewCount } = state.rating;

    if (reviewCount === 0) {
        return (
            <section aria-label="Course rating">
                <RatingStars value={0} />
                <span> No reviews yet</span>
            </section>
        );
    }

    return (
        <section aria-label="Course rating">
            <RatingStars value={averageRating} />
            <span> {averageRating.toFixed(1)} ({reviewCount} {reviewCount === 1 ? "review" : "reviews"})</span>
        </section>
    );
}
