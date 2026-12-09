import { useState } from "react";
import { Link } from "react-router-dom";
import CourseRatingSummary from "../components/organisms/CourseRatingSummary.jsx";
import LearnerReviewPanel from "../components/organisms/LearnerReviewPanel.jsx";
import ReviewList from "../components/organisms/ReviewList.jsx";
import "../reviews.css";
import {
    createReview,
    getCourseRating,
    getCourseReviews,
    getMyEnrollments,
    getMyReview,
} from "../services/reviewApi.js";

export default function CourseReviewsPage({
    courseId,
    isLearner = false,
    backTo,
    loadRating = getCourseRating,
    loadReviews = getCourseReviews,
    loadEnrollments = getMyEnrollments,
    loadMyReview = getMyReview,
    submitReview = createReview,
}) {
    const [refreshKey, setRefreshKey] = useState(0);

    return (
        <article aria-label="Course reviews page" className="m4-theme m4-page m5-reviews">
            {backTo && (
                <Link to={backTo} className="m4-button-secondary m5-back-link">
                    Back to course
                </Link>
            )}
            <p className="m5-eyebrow">FIELDWORK / COURSE REVIEWS</p>
            <header className="m4-page-header">
                <h1 className="m4-page-title">Course reviews</h1>
                <p className="m4-page-description">See what learners thought of this course.</p>
            </header>

            <div className="m4-card m5-rating-card">
                <CourseRatingSummary courseId={courseId} loadRating={loadRating} refreshKey={refreshKey} />
            </div>

            {isLearner && (
                <LearnerReviewPanel
                    courseId={courseId}
                    loadEnrollments={loadEnrollments}
                    loadMyReview={loadMyReview}
                    submitReview={submitReview}
                    onSubmitted={() => setRefreshKey((value) => value + 1)}
                />
            )}

            <section className="m5-section" aria-labelledby="learner-reviews-heading">
                <h2 id="learner-reviews-heading">What learners say</h2>
                <ReviewList courseId={courseId} loadReviews={loadReviews} refreshKey={refreshKey} />
            </section>
        </article>
    );
}
