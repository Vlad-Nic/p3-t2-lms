import { useEffect, useState } from "react";
import CourseEnrollmentAction from "../../enrollments/components/organisms/CourseEnrollmentAction.jsx";
import { getCourse } from "../services/courseApi.js";
import "../styles/courses.css";

// Match the documented HTTP meanings without displaying private backend messages.
// This is presentation of an API decision, not frontend enforcement of permissions.
const COURSE_ACCESS_MESSAGES = new Map([
    [401, "Please sign in to view this course."],
    [403, "You do not have permission to view this course."],
    [404, "Course not found."],
]);

// Page-level data loading belongs here, not inside the reusable CourseCard.
// Tests can supply loadCourse; the default HTTP client reads the Identity session.
// The default loader calls GET /api/v1/courses/{id}; the server decides who may see drafts.
export default function CourseDetailsPage({
                                              courseId,
                                              loadCourse = getCourse,
                                              learnerId = null,
                                              children,
                                          }) {
    // Incrementing this number asks the effect to retry the same course.
    const [attempt, setAttempt] = useState(0);
    // Keep the request status and its course together so stale data can be cleared.
    const [state, setState] = useState({ status: "loading", course: null });

    // Changing the selected course, loader or retry attempt starts a new effect.
    useEffect(() => {
        // This flag belongs to this effect run, not to every request made by the page.
        let current = true;
        // Hide the previous course/error when the selection changes or a retry starts.
        setState({ status: "loading", course: null });

        async function load() {
            try {
                // Reject a missing or unusable ID before asking the loader for data.
                const validId =
                    (typeof courseId === "string" && courseId.trim().length > 0) ||
                    (typeof courseId === "number" && Number.isFinite(courseId));
                if (!validId) throw new Error("A course ID is required.");

                // await supports the promise returned by either the API or a test loader.
                const course = await loadCourse(courseId);
                // Never show malformed data or a different course than the one selected.
                if (
                    !course ||
                    Array.isArray(course) ||
                    String(course.id) !== String(courseId) ||
                    typeof course.title !== "string" ||
                    typeof course.description !== "string"
                ) {
                    throw new Error("Invalid course response.");
                }

                // A completed request may update the page only while it is still current.
                if (current) setState({ status: "success", course });
            } catch (error) {
                // Clear old details on failure; do not substitute fictional course data.
                // The team API convention carries a numeric status on the thrown error.
                const accessMessage = COURSE_ACCESS_MESSAGES.get(error?.status);
                if (current) {
                    setState({
                        status: "error",
                        course: null,
                        message: accessMessage ?? "Unable to load course. Please try again.",
                        canRetry: accessMessage === undefined,
                    });
                }
            }
        }

        load();
        return () => {
            // Ignore responses after unmount, a retry, or a different selected course.
            current = false;
        };
    }, [courseId, loadCourse, attempt]);

    // role="status" announces the loading message to assistive technology.
    if (state.status === "loading") {
        return <p role="status" className="m2-courses">Loading course...</p>;
    }

    // Access/missing-resource errors show safe messages without a misleading Retry.
    // Other failures retain Retry; the next attempt returns to the loading view.
    if (state.status === "error") {
        return (
            <section aria-label="Course details" className="m2-courses">
                <p role="alert">{state.message}</p>
                {state.canRetry && (
                    <button type="button" onClick={() => setAttempt((value) => value + 1)}>
                        Retry
                    </button>
                )}
            </section>
        );
    }

    // Success reaches this view only after the loader result has been checked.
    // Category, trainer, objectives and prerequisites are optional: a draft may
    // have none, so each section only appears when the API sent data for it.
    const { course } = state;
    const objectives = Array.isArray(course.objectives) ? course.objectives : [];
    const prerequisites = Array.isArray(course.prerequisites) ? course.prerequisites : [];
    return (
        <article aria-label="Course details" className="m2-courses">
            <h1>{course.title}</h1>
            <p>{course.description}</p>
            {course.category?.name && <p>Category: {course.category.name}</p>}
            {course.trainer?.displayName && <p>Trainer: {course.trainer.displayName}</p>}

            {learnerId != null && course.status === "PUBLISHED" && course.isActive === true && (
                <CourseEnrollmentAction key={`${learnerId}:${course.id}`}
                    courseId={course.id} learnerId={learnerId} />
            )}

            {objectives.length > 0 && (
                <section aria-label="Objectives">
                    <h2>What you will learn</h2>
                    {/* The API already sorts objectives by position. */}
                    <ol>
                        {objectives.map((objective) => (
                            <li key={objective.id}>{objective.text}</li>
                        ))}
                    </ol>
                </section>
            )}

            {prerequisites.length > 0 && (
                <section aria-label="Prerequisites">
                    <h2>Complete these courses first</h2>
                    <ul>
                        {prerequisites.map((required) => (
                            <li key={required.id}>{required.title}</li>
                        ))}
                    </ul>
                </section>
            )}

            {children}
        </article>
    );
}
