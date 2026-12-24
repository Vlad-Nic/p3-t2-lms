import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import Button from "../../../../components/atoms/Button.jsx";
import { enrollmentService } from "../../services/enrollmentService.js";

const eligible = ["ACTIVE", "CONFIRMED", "COMPLETED"];
function matches(item, courseId, learnerId) {
    return String(item?.courseId) === String(courseId) &&
        String(item?.learnerId) === String(learnerId);
}
function stateFor(item, newlyEnrolled = false) {
    if (eligible.includes(item?.status)) return { status: "enrolled", newlyEnrolled };
    if (item?.status === "PENDING") return { status: "pending", id: item.id };
    if (item?.status === "REJECTED") return { status: "rejected", reason: item.rejectionReason };
    return { status: "available" };
}

export default function CourseEnrollmentAction({ courseId, learnerId }) {
    return <EnrollmentAction key={`${courseId}:${learnerId}`} courseId={courseId} learnerId={learnerId} />;
}
function EnrollmentAction({ courseId, learnerId }) {
    const [revision, setRevision] = useState(0);
    const [state, setState] = useState({ status: "loading" });
    const pending = useRef(false);
    const mounted = useRef(false);
    useEffect(() => { mounted.current = true; return () => { mounted.current = false; }; }, []);
    useEffect(() => {
        let current = true;
        setState({ status: "loading" });
        async function load() {
            try {
                const items = await enrollmentService.getEnrollments();
                if (!Array.isArray(items)) throw new Error("Invalid enrollment response");
                const matching = items.filter(i => matches(i, courseId, learnerId));
                const item = matching.find(i => eligible.includes(i.status) || i.status === "PENDING")
                    ?? matching.find(i => i.status === "REJECTED");
                if (current) setState(stateFor(item));
            } catch {
                if (current) setState({ status: "error", message: "Unable to check your enrollment. Please try again." });
            }
        }
        load();
        return () => { current = false; };
    }, [courseId, learnerId, revision]);

    useEffect(() => {
        if (state.status !== "pending") return;
        let current = true;
        let timer;
        const deadline = Date.now() + 45000;
        async function poll() {
            try {
                const item = await enrollmentService.getEnrollment(state.id);
                if (!current) return;
                if (!matches(item, courseId, learnerId) || ![...eligible, "PENDING", "REJECTED"].includes(item.status))
                    throw new Error("Invalid enrollment response");
                if (item.status !== "PENDING") setState(stateFor(item, true));
                else if (Date.now() >= deadline) setState({ status: "error", message: "Enrollment is still pending. Check its status again shortly." });
                else timer = setTimeout(poll, 1000);
            } catch {
                if (current) setState({ status: "error", message: "Unable to check your enrollment. Please try again." });
            }
        }
        timer = setTimeout(poll, 1000);
        return () => { current = false; clearTimeout(timer); };
    }, [state.status, state.id, courseId, learnerId]);

    async function enroll() {
        if (pending.current || !["available", "rejected"].includes(state.status)) return;
        if (!window.confirm("Are you sure you want to enroll in this course?")) return;
        pending.current = true;
        setState({ status: "submitting" });
        try {
            // Numeric IDs are only for legacy preview fixtures; UUIDs remain strings.
            const result = await enrollmentService.enroll(/^\d+$/.test(String(courseId)) ? Number(courseId) : courseId);
            if (!matches(result, courseId, learnerId) || ![...eligible, "PENDING", "REJECTED"].includes(result.status))
                throw new Error("Invalid enrollment response");
            if (mounted.current) setState(stateFor(result, true));
        } catch {
            if (mounted.current) setState({ status: "error", message: "Unable to confirm enrollment. Check your enrollment status before trying again." });
        } finally { pending.current = false; }
    }

    return <section aria-label="Course enrollment">
        {state.status === "loading" && <p role="status">Checking enrollment...</p>}
        {state.status === "pending" && <p role="status">Enrollment pending — validating course...</p>}
        {state.status === "rejected" && <p role="alert">Enrollment rejected{state.reason ? `: ${state.reason}` : "."}</p>}
        {state.status === "error" && <>
            <p role="alert">{state.message}</p>
            <Button onClick={() => setRevision(value => value + 1)}>Check enrollment status</Button>
        </>}
        {["available", "submitting", "rejected"].includes(state.status) && <Button disabled={state.status === "submitting"} onClick={enroll}>
            {state.status === "submitting" ? "Enrolling..." : state.status === "rejected" ? "Enroll again" : "Enroll now"}
        </Button>}
        {state.status === "enrolled" && <>
            <p role="status">{state.newlyEnrolled ? "Successfully enrolled in the course." : "You are already enrolled in this course."}</p>
            <Link to="/my-learning">Go to My Learning</Link>
        </>}
    </section>;
}
