import { Link } from "react-router-dom";
import CourseRatingSummary from "./CourseRatingSummary.jsx";
import { getCourseRating } from "../../services/reviewApi.js";

export default function CourseReviewsTeaser({ courseId, loadRating = getCourseRating }) {
    return (
        <section aria-labelledby="course-reviews-teaser-heading">
            <h2 id="course-reviews-teaser-heading">Reviews</h2>
            <CourseRatingSummary courseId={courseId} loadRating={loadRating} quiet />
            <Link to={`/courses/${courseId}/reviews`}>See all reviews</Link>
        </section>
    );
}
