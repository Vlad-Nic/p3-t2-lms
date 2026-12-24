import { useState } from "react";
import Button from "../../../../components/atoms/Button.jsx";
import Card from "../atoms/Card.jsx";
import StatusBadge from "../atoms/StatusBadge.jsx";
import FeedbackMessage from "../molecules/FeedbackMessage.jsx";
import LoadingState from "../molecules/LoadingState.jsx";
import AssessmentResult from "./AssessmentResult.jsx";
import { resultView } from "../../services/assessmentApi.js";
import { assessmentService } from "../../services/assessmentService.js";

export default function TrainerResults({ detail, busy: parentBusy }) {
    const [open, setOpen] = useState(false);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");
    const [attempts, setAttempts] = useState([]);
    const [result, setResult] = useState(null);
    const [loaded, setLoaded] = useState(false);
    async function load() {
        setOpen(true); setBusy(true); setError(""); setLoaded(false);
        try { setAttempts(await assessmentService.getAssessmentResults(detail.assessment.id)); setLoaded(true); }
        catch (err) { setError(err?.message || "Unable to load assessment results."); }
        finally { setBusy(false); }
    }
    async function view(id) {
        setBusy(true); setError("");
        try {
            const attempt = attempts.find(a => a.id === id);
            setResult(Array.isArray(attempt?.answers) ? resultView(attempt) : await assessmentService.getResultDetails(id));
        }
        catch (err) { setError(err?.message || "Unable to load result details."); }
        finally { setBusy(false); }
    }
    const disabled = busy || parentBusy;
    return <Card as="section" className="m4-trainer-results">
        <h2>Learner results</h2>
        {!open ? <Button className="m4-button-secondary" disabled={disabled} onClick={load}>View learner results</Button> : <>
            <div className="m4-results-toolbar">
                {result ? <Button className="m4-button-secondary" disabled={disabled} onClick={() => { setResult(null); setError(""); }}>Back to results</Button> :
                    <Button className="m4-button-secondary" disabled={disabled} onClick={() => { setOpen(false); setResult(null); setError(""); }}>Hide learner results</Button>}
            </div>
            <FeedbackMessage type="error" message={error} />
            {busy && <LoadingState message="Loading results..." />}
            {!busy && !loaded && <Button disabled={disabled} onClick={load}>Retry results</Button>}
            {result ? <AssessmentResult result={result} detail={detail} trainer historical busy={disabled} /> : loaded && (attempts.length === 0 ? <p>No attempts submitted yet.</p> : <div className="m4-table-wrapper"><table className="m4-attempt-table"><thead><tr><th>Learner</th><th>Score</th><th>Result</th><th>Submitted</th><th>Actions</th></tr></thead><tbody>{attempts.map(a => <tr key={a.id}><td>{a.learnerName?.trim() || `Learner #${a.learnerId}`}</td><td>{a.score}/{a.maxScore} ({Number(a.percentage).toFixed(0)}%)</td><td><StatusBadge status={a.passed ? "PASSED" : "FAILED"} /></td><td>{new Date(a.submittedAt).toLocaleString()}</td><td><Button className="m4-button-secondary m4-attempt-action" disabled={disabled} onClick={() => view(a.id)}>View result</Button></td></tr>)}</tbody></table></div>)}
        </>}
    </Card>;
}
