import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import Button from "../../../../components/atoms/Button.jsx";
import { enrollmentService } from "../../services/enrollmentService.js";

function matchesEnrollment(item, courseId, learnerId) {
    return String(item?.courseId) === String(courseId) &&
        String(item?.learnerId) === String(learnerId) &&
        (item?.status === "ACTIVE" || item?.status === "COMPLETED");
}

// Mounted only for a learner viewing an active, published course. The server
// still enforces authentication, ownership and eligibility on every request.
export default function CourseEnrollmentAction({ courseId, learnerId }) {
    const [revision, setRevision] = useState(0);
    const [state, setState] = useState({ status: "loading" });
    const pending = useRef(false);

    useEffect(() => {
        let current = true;
        setState({ status: "loading" });
        async function load() {
            try {
                const items = await enrollmentService.getEnrollments();
                if (!Array.isArray(items)) throw new Error("Invalid enrollment response");
                const enrolled = items.some(item => matchesEnrollment(item, courseId, learnerId));
                if (current) setState({ status: enrolled ? "enrolled" : "available" });
            } catch {
                if (current) setState({ status: "error", message: "Unable to check your enrollment. Please try again." });
            }
        }
        load();
        return () => { current = false; };
    }, [courseId, learnerId, revision]);

    async function enroll() {
        if (pending.current || state.status !== "available") return;
        if (!window.confirm("Are you sure you want to enroll in this course?")) return;
        pending.current = true;
        setState({ status: "submitting" });
        try {
            const result = await enrollmentService.enroll(Number(courseId));
            if (!matchesEnrollment(result, courseId, learnerId)) throw new Error("Invalid enrollment response");
            setState({ status: "enrolled", newlyEnrolled: true });
        } catch {
            // A request may have committed even when its response was lost.
            // Recheck server state before offering another write.
            setState({ status: "error", message: "Unable to confirm enrollment. Check your enrollment status before trying again." });
        } finally {
            pending.current = false;
        }
    }

    return (
        <section aria-label="Course enrollment">
            {state.status === "loading" && <p role="status">Checking enrollment...</p>}
            {state.status === "error" && (
                <>
                    <p role="alert">{state.message}</p>
                    <Button onClick={() => setRevision(value => value + 1)}>Check enrollment status</Button>
                </>
            )}
            {(state.status === "available" || state.status === "submitting") && (
                <Button disabled={state.status === "submitting"} onClick={enroll}>
                    {state.status === "submitting" ? "Enrolling..." : "Enroll now"}
                </Button>
            )}
            {state.status === "enrolled" && (
                <>
                    <p role="status">{state.newlyEnrolled ? "Successfully enrolled in the course." : "You are already enrolled in this course."}</p>
                    <Link to="/my-learning">Go to My Learning</Link>
                </>
            )}
        </section>
    );
}
