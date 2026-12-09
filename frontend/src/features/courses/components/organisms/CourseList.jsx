import CourseCard from "./CourseCard.jsx";

// courseHref (optional) builds each card's details link, for example
// (course) => `/courses/${course.id}`. Without it, cards have no link.
export default function CourseList({ courses, courseHref }) {
    if (courses.length === 0) {
        // Step 25: dashed "empty results" panel with a hint.
        return (
            <div className="m2-empty">
                <p>No courses available.</p>
                <p className="m2-card__meta">Try a different phrase or clear the category filter.</p>
            </div>
        );
    }

    return (
        <ul aria-label="Courses" className="m2-card-grid">
            {courses.map((course) => (
                <li key={course.id}>
                    <CourseCard course={course} href={courseHref?.(course)} />
                </li>
            ))}
        </ul>
    );
}
