import { useEffect, useState } from "react";
import Button from "../../../components/atoms/Button.jsx";
import Card from "../components/atoms/Card.jsx";
import StatusBadge from "../components/atoms/StatusBadge.jsx";
import PageHeader from "../components/molecules/PageHeader.jsx";
import LoadingState from "../components/molecules/LoadingState.jsx";
import FeedbackMessage from "../components/molecules/FeedbackMessage.jsx";
import EmptyState from "../components/molecules/EmptyState.jsx";
import AssessmentResult from "../components/organisms/AssessmentResult.jsx";
import { USE_MOCK_API } from "../../../config/apiConfig.js";
import { loadEnrollmentCourses } from "../services/enrollmentCourseService.js";
import { assessmentService } from "../services/assessmentService.js";
import "../styles/m4-base.css";
import "../styles/my-learning.css";
import "../styles/assessments.css";

export default function LearnerAttemptHistoryPage({ onBackToLearning }) {
    const [attempts, setAttempts] = useState([]);
    const [courses, setCourses] = useState([]);
    const [result, setResult] = useState(null);
    const [loading, setLoading] = useState(true);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");
    const [loadError, setLoadError] = useState("");
    const [retry, setRetry] = useState(0);
    useEffect(() => {
        let active = true;
        setLoading(true); setLoadError(""); setError("");
        assessmentService.getMyAttempts().then(async data => {
            if (!active) return;
            setAttempts(data);
            const courseAttempts = data.filter(attempt => attempt.courseId != null);
            const metadata = courseAttempts.length ? await loadEnrollmentCourses(courseAttempts, USE_MOCK_API) : [];
            if (active) setCourses(metadata);
        }).catch(err => {
            if (active) setLoadError(err?.message || "Unable to load attempt history.");
        }).finally(() => { if (active) setLoading(false); });
        return () => { active = false; };
    }, [retry]);
    async function open(id) {
        if (busy) return;
        setBusy(true); setError("");
        try { setResult(await assessmentService.getAttemptDetails(id)); }
        catch (err) { setError(err?.message || "Unable to load attempt details."); }
        finally { setBusy(false); }
    }
    return <main className="m4-theme m4-page">
        <PageHeader title="Assessment history." description="Your previous attempts, including completed or cancelled enrollments." />
        <div className="m4-history-navigation"><Button className="m4-button-secondary" disabled={busy} onClick={onBackToLearning}>Back to My Learning</Button></div>
        <FeedbackMessage type="error" message={error} />
        {loading ? <LoadingState message="Loading attempt history..." /> : loadError ? <Card>
            <FeedbackMessage type="error" message={loadError} /><Button onClick={() => setRetry(n => n + 1)}>Try again</Button>
        </Card> : result ? <AssessmentResult result={result} historical busy={busy} onBack={() => setResult(null)} /> : attempts.length === 0 ? <EmptyState title="No assessments attempted yet." /> : <Card className="m4-table-wrapper">
            <table className="m4-attempt-table"><thead><tr><th>Assessment</th><th>Score</th><th>Result</th><th>Submitted</th><th>Actions</th></tr></thead><tbody>
                {attempts.map(a => <tr key={a.id}><td>{a.assessmentTitle ?? `Assessment #${a.assessmentId}`}{a.courseId != null && <p className="m4-history-course">{courses.find(course => String(course.id) === String(a.courseId))?.title ?? `Course #${a.courseId}`}</p>}</td><td>{a.score}/{a.maxScore} ({Number(a.percentage).toFixed(0)}%)</td><td><StatusBadge status={a.passed ? "PASSED" : "FAILED"} /></td><td>{new Date(a.submittedAt).toLocaleString()}</td><td><Button className="m4-button-secondary m4-attempt-action" disabled={busy} onClick={() => open(a.id)}>View attempt</Button></td></tr>)}
            </tbody></table>
        </Card>}
    </main>;
}
