// Route wrapper for /courses/:courseId (Step 18): reads the id from the URL
// and hands it to CourseDetailsPage, which loads and shows the course.
import { Link, useParams } from "react-router-dom";
import { loadSession } from "../../identity/services/session.js";
import { hasAnyRole, ROLES } from "../../identity/auth/roles.js";
import CourseDetailsPage from "./CourseDetailsPage.jsx";
import CourseReviewsTeaser from "../../reviews/components/organisms/CourseReviewsTeaser.jsx";

export default function CourseDetailsRoute({ loadCourse, loadRating }) {
    const { courseId } = useParams();
    const user = loadSession()?.user;
    const learnerId = hasAnyRole(user, [ROLES.LEARNER]) ? user.id : null;
    const loaderProps = loadCourse ? { loadCourse } : {};
    const ratingProps = loadRating ? { loadRating } : {};
    return (
        <>
            <p>
                <Link to="/courses">Back to the catalogue</Link>
            </p>
            {/* key resets the page state when moving from one course to another */}
            <CourseDetailsPage key={courseId} courseId={courseId} learnerId={learnerId} {...loaderProps}>
                {/* M5: rating summary and link to the course reviews page, shown only once the course loads */}
                <CourseReviewsTeaser courseId={courseId} {...ratingProps} />
            </CourseDetailsPage>
        </>
    );
}
