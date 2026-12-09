import Card from '../atoms/Card.jsx';
import StatusBadge from '../atoms/StatusBadge.jsx';
import Button from '../../../../components/atoms/Button.jsx';
import AssessmentForm from './AssessmentForm.jsx';

export default function AssessmentDetails({ detail, busy, editing, onEdit, onCancel, onUpdate, onDelete, onStatus }) {
    const { assessment, questions } = detail;
    const draft = assessment.status === 'DRAFT';
    return (
        <>
            <Card as="section">
                <StatusBadge status={assessment.status} />
                <h2>{assessment.title}</h2>
                <p>{assessment.description}</p>
                <p>Passing score: {assessment.passingPercentage}%</p>
                <p>Questions: {questions.length} · Total points: {questions.reduce((sum, q) => sum + q.points, 0)}</p>
                <div className="m4-trainer-actions">
                    {draft && !editing && <>
                        <Button className="m4-button-secondary" disabled={busy} onClick={onEdit}>Edit assessment</Button>
                        <Button className="m4-button-danger" disabled={busy} onClick={onDelete}>Delete assessment</Button>
                        <Button className="m4-button-primary" disabled={busy} onClick={() => onStatus('publish')}>Publish assessment</Button>
                    </>}
                    {assessment.status === 'PUBLISHED' && <Button className="m4-button-danger" disabled={busy} onClick={() => onStatus('close')}>Close assessment</Button>}
                </div>
            </Card>
            {draft && editing && <AssessmentForm key={assessment.id} initialValues={assessment} heading="Edit assessment" submitLabel="Save changes" onSubmit={onUpdate} onCancel={onCancel} busy={busy} />}
        </>
    );
}
