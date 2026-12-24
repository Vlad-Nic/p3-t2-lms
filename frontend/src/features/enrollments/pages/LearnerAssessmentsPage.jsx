import { useEffect, useState } from "react";
import { useParams, useNavigate } from "react-router-dom";
import Button from "../../../components/atoms/Button.jsx";
import Card from "../components/atoms/Card.jsx";
import StatusBadge from "../components/atoms/StatusBadge.jsx";
import FeedbackMessage from "../components/molecules/FeedbackMessage.jsx";
import LoadingState from "../components/molecules/LoadingState.jsx";
import EmptyState from "../components/molecules/EmptyState.jsx";
import AssessmentAttempt from "../components/organisms/AssessmentAttempt.jsx";
import AssessmentResult from "../components/organisms/AssessmentResult.jsx";
import { assessmentService } from "../services/assessmentService.js";
import { enrollmentService } from "../services/enrollmentService.js";
import { loadEnrollmentCourses } from "../services/enrollmentCourseService.js";
import { demoCourses } from "../mocks/enrollmentMock.js";
import { USE_MOCK_API } from "../../../config/apiConfig.js";
import "../styles/m4-base.css";
import "../styles/my-learning.css";
import "../styles/assessments.css";

function errorMessage(err, fallback) {
    return typeof err?.message === "string" && err.message.trim() ? err.message : fallback;
}

export default function LearnerAssessmentsPage() {
    const { courseId } = useParams();
    return <LearnerWorkspace key={courseId} courseId={courseId} />;
}

function LearnerWorkspace({ courseId }) {
    const navigate = useNavigate();
    const [assessments, setAssessments] = useState([]);
    const [attempts, setAttempts] = useState([]);
    const [detail, setDetail] = useState(null);
    const [result, setResult] = useState(null);
    const [stage, setStage] = useState("list");
    const [loading, setLoading] = useState(true);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");
    const [loadError, setLoadError] = useState("");
    const [historyError, setHistoryError] = useState("");
    const [retry, setRetry] = useState(0);
    const [canSubmit, setCanSubmit] = useState(USE_MOCK_API);
    const requestCourseId = USE_MOCK_API ? Number(courseId) : courseId;
    const [liveCourse, setLiveCourse] = useState(null);
    const course = USE_MOCK_API ? demoCourses.find(c => c.id === Number(courseId)) : liveCourse;
    useEffect(() => {
        if (USE_MOCK_API) return;
        let active = true;
        loadEnrollmentCourses([{ courseId: requestCourseId }], false).then(courses => {
            if (active) setLiveCourse(courses.find(c => String(c.id) === courseId) ?? null);
        }).catch(() => { /* Course title fallback remains available. */ });
        return () => { active = false; };
    }, [courseId]);

    useEffect(() => {
        let active = true;
        async function load() {
            setLoading(true);
            setLoadError("");
            setHistoryError("");
            setError("");
            setAssessments([]);
            setAttempts([]);
            try {
                const data = await assessmentService.getPublishedAssessments(requestCourseId);
                if (!active) return;
                setAssessments(data);
                try {
                    let enrollments = !USE_MOCK_API ? await enrollmentService.getEnrollments() : [];
                    if (active && !USE_MOCK_API) setCanSubmit(enrollments.some(e => String(e.courseId) === courseId && e.status === "CONFIRMED"));
                    const history = await assessmentService.getMyAttempts();
                    if (USE_MOCK_API && history.some(a => a.courseId == null)) enrollments = await enrollmentService.getEnrollments();
                    const ids = new Set(enrollments.filter(e => String(e.courseId) === courseId).map(e => String(e.id)));
                    if (active) setAttempts(history.filter(a => a.courseId != null ? String(a.courseId) === courseId : ids.has(String(a.enrollmentId)))
                        .sort((a, b) => new Date(b.submittedAt) - new Date(a.submittedAt) || b.id - a.id));
                } catch (err) {
                    if (active) setHistoryError(errorMessage(err, "Unable to load attempt history."));
                }
            } catch (err) {
                if (active) setLoadError(errorMessage(err, "Unable to load assessments. Please try again."));
            } finally {
                if (active) setLoading(false);
            }
        }
        load();
        return () => { active = false; };
    }, [courseId, retry]);

    async function startAssessment(id) {
        if (busy || !canSubmit) return;
        setBusy(true); setError("");
        try {
            const data = await assessmentService.getLearnerAssessment(id);
            if (!data.questions.length) throw new Error("This assessment has no questions.");
            setDetail(data); setResult(null); setStage("attempt");
        } catch (err) { setError(errorMessage(err, "Unable to open assessment.")); }
        finally { setBusy(false); }
    }

    async function submitAssessment(answers) {
        if (busy) return;
        setBusy(true); setError("");
        try {
            const data = await assessmentService.submitAssessment(detail.assessment.id, answers);
            setResult(data); setStage("result");
            setAttempts(previous => [data.attempt, ...previous.filter(a => a.id !== data.attempt.id)]);
        } catch (err) { setError(errorMessage(err, "Unable to submit assessment. Please try again.")); }
        finally { setBusy(false); }
    }

    async function viewAttempt(attempt) {
        if (busy) return;
        setBusy(true); setError("");
        try {
            const data = await assessmentService.getAttemptDetails(attempt.id);
            let metadata = null;
            if (data.attempt.passingPercentage == null && assessments.some(a => a.id === attempt.assessmentId)) {
                try { metadata = await assessmentService.getLearnerAssessment(attempt.assessmentId); }
                catch { /* Historical scores remain usable without question metadata. */ }
            }
            setDetail(metadata); setResult(data); setStage("history");
        } catch (err) { setError(errorMessage(err, "Unable to load attempt details.")); }
        finally { setBusy(false); }
    }

    function backToList() {
        setStage("list"); setDetail(null); setResult(null); setError("");
    }
    function exitAssessment() {
        if (!busy && window.confirm("Exit this assessment? Your unsaved answers will be lost.")) backToList();
    }
    return <main className="m4-theme m4-page">
        <header className="m4-page-header">
            {stage === "list" && <Button className="m4-button-secondary" disabled={busy} onClick={() => navigate("/my-learning")}>Back to My Learning</Button>}
            <p className="m4-eyebrow">FIELDWORK / ASSESSMENTS</p>
            <h1 className="m4-page-title">{stage === "list" ? "Test your knowledge." : stage === "attempt" ? detail.assessment.title : "Your results."}</h1>
            <p className="m4-page-description">{course?.title ?? `Course #${courseId}`}</p>
            {USE_MOCK_API && <p className="m4-enrollment-date">Preview mode — simulated assessment service</p>}
        </header>
        <FeedbackMessage type="error" message={error} />
        {loading ? <LoadingState message="Loading assessments..." /> : loadError ? <Card>
            <FeedbackMessage type="error" message={loadError} />
            <Button className="m4-button-secondary" onClick={() => setRetry(n => n + 1)}>Try again</Button>
        </Card> : stage === "list" ? <>
            <section className="m4-learning-section">
                <h2>Available assessments</h2>
                {!canSubmit && <p>Only confirmed enrollments can submit assessments. Your attempt history remains available.</p>}
                {assessments.length === 0 ? <EmptyState title="No assessments available yet." description="Published assessments will appear here." /> : <div className="m4-course-grid">
                    {assessments.map(a => <Card as="article" key={a.id}>
                        <StatusBadge status={a.status} />
                        <h3>{a.title}</h3><p>{a.description}</p><p>Passing score: <strong>{a.passingPercentage}%</strong></p>
                        <Button className="m4-button-primary" disabled={busy || !canSubmit} onClick={() => startAssessment(a.id)}>Start assessment</Button>
                    </Card>)}
                </div>}
            </section>
            <section className="m4-learning-section">
                <h2>Attempt history</h2>
                {historyError ? <Card className="m4-history-error"><FeedbackMessage type="error" message={historyError} /><Button className="m4-button-secondary" disabled={busy} onClick={() => setRetry(n => n + 1)}>Retry history</Button></Card> : null}
                {attempts.length === 0 ? (!historyError && <EmptyState title="No assessments attempted yet." />) : <Card className="m4-table-wrapper">
                    <table className="m4-attempt-table"><thead><tr><th>Assessment</th><th>Score</th><th>Result</th><th>Submitted</th><th>Actions</th></tr></thead><tbody>
                        {attempts.map(a => <tr key={a.id}><td>{a.assessmentTitle ?? assessments.find(item => item.id === a.assessmentId)?.title ?? `Assessment #${a.assessmentId}`}</td><td>{Number(a.percentage).toFixed(0)}%</td><td><StatusBadge status={a.passed ? "PASSED" : "FAILED"} /></td><td>{new Date(a.submittedAt).toLocaleString()}</td><td><Button className="m4-button-secondary m4-attempt-action" disabled={busy} onClick={() => viewAttempt(a)}>View attempt</Button></td></tr>)}
                    </tbody></table>
                </Card>}
            </section>
        </> : stage === "attempt" ? <AssessmentAttempt key={detail.assessment.id} detail={detail} busy={busy} onSubmit={submitAssessment} onCancel={exitAssessment} /> : <AssessmentResult result={result} detail={detail} busy={busy} historical={stage === "history"} onRetake={canSubmit ? () => startAssessment(detail.assessment.id) : undefined} onBack={backToList} />}
    </main>;
}
