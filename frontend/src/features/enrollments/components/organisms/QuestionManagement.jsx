import { useState } from 'react';
import Button from '../../../../components/atoms/Button.jsx';
import Card from '../atoms/Card.jsx';
import FeedbackMessage from '../molecules/FeedbackMessage.jsx';

const MAX_INT = 2147483647;
const validInteger = value => Number.isInteger(Number(value)) && Number(value) > 0 && Number(value) <= MAX_INT;
const nextOrder = items => Math.max(0, ...items.map(item => item.displayOrder)) + 1;

function QuestionMetadataForm({ question, busy, onSave, onCancel }) {
    const [text, setText] = useState(question.questionText);
    const [points, setPoints] = useState(String(question.points));
    const valid = text.trim() && validInteger(points);
    return <form className="m4-editor-form m4-inline-editor" onSubmit={event => {
        event.preventDefault();
        if (!busy && valid) onSave({ questionText: text.trim(), points: Number(points), displayOrder: question.displayOrder });
    }}>
        <label>Edit question text<textarea required value={text} disabled={busy} onChange={e => setText(e.target.value)} /></label>
        <label>Edit question points<input required type="number" min="1" max={MAX_INT} step="1" value={points} disabled={busy} onChange={e => setPoints(e.target.value)} /></label>
        <div className="m4-trainer-actions">
            <Button type="submit" className="m4-button-primary" disabled={busy || !valid}>Save question</Button>
            <Button className="m4-button-secondary" disabled={busy} onClick={onCancel}>Cancel</Button>
        </div>
    </form>;
}

function OptionForm({ option, defaultOrder, hasOtherCorrect, busy, onSave, onCancel }) {
    const [text, setText] = useState(option?.optionText ?? '');
    const [correct, setCorrect] = useState(option?.correct ?? false);
    const order = option?.displayOrder ?? defaultOrder;
    const [error, setError] = useState("");
    const valid = text.trim() && validInteger(order);
    return <form className="m4-editor-form m4-inline-editor" onSubmit={event => {
        event.preventDefault();
        if (busy || !valid) return;
        if (correct && hasOtherCorrect) {
            setError("A question can have only one correct answer. Unmark the existing correct answer first.");
            return;
        }
        setError("");
        onSave({ optionText: text.trim(), correct, displayOrder: order });
    }}>
        <label>Answer text<input required value={text} disabled={busy} onChange={e => setText(e.target.value)} /></label>
        <label className="m4-correct-toggle"><input type="checkbox" checked={correct} disabled={busy} onChange={e => { setCorrect(e.target.checked); setError(""); }} /> Correct answer</label>
        <FeedbackMessage type="error" message={error} />
        <div className="m4-trainer-actions">
            <Button type="submit" className="m4-button-primary" disabled={busy || !valid}>Save option</Button>
            <Button className="m4-button-secondary" disabled={busy} onClick={onCancel}>Cancel</Button>
        </div>
    </form>;
}

export default function QuestionManagement({ questions, editable, busy, onUpdateQuestion, onDeleteQuestion, onApproveQuestion, onAddOption, onUpdateOption, onDeleteOption }) {
    const [editor, setEditor] = useState(null);
    const cancel = () => setEditor(null);
    async function save(operation) {
        if (await operation()) cancel();
    }
    const locked = busy || Boolean(editor);
    return <Card as="section">
        <h2>Assessment questions</h2>
        {questions.length === 0 && <p>No questions added yet.</p>}
        {questions.map((question, index) => <article className="m4-trainer-question" key={question.id}>
            <p className="m4-eyebrow">QUESTION {index + 1} · {question.points} POINTS</p>
            <h3>{question.questionText}</h3>
            {question.source === "AI" && <p>AI-generated · {question.status}</p>}
            {editable && <div className="m4-trainer-actions">
                {onApproveQuestion && question.status === "DRAFT" && <Button className="m4-button-primary" disabled={locked} onClick={() => onApproveQuestion(question.id)}>Approve question</Button>}
                <Button className="m4-button-secondary" disabled={locked} onClick={() => setEditor({ type: 'question', questionId: question.id })}>Edit question</Button>
                <Button className="m4-button-danger" disabled={locked} onClick={() => onDeleteQuestion(question.id)}>Delete question</Button>
                <Button className="m4-button-secondary" disabled={locked} onClick={() => setEditor({ type: 'add', questionId: question.id })}>Add option</Button>
            </div>}
            {editable && editor?.type === 'question' && editor.questionId === question.id && <QuestionMetadataForm question={question} busy={busy} onCancel={cancel} onSave={data => save(() => onUpdateQuestion(question.id, data))} />}
            {question.options.length === 0 && <p>No answer options yet.</p>}
            {question.options.map(option => <div key={option.id} className={'m4-trainer-option' + (option.correct ? ' m4-correct-option' : '')}>
                <span>{option.optionText}</span>
                {option.correct && <strong>Correct answer</strong>}
                {editable && <div className="m4-trainer-actions">
                    <Button className="m4-option-icon m4-option-edit" aria-label="Edit option" title="Edit option" disabled={locked} onClick={() => setEditor({ type: 'option', questionId: question.id, optionId: option.id })}><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M13.5 6.5l4 4M4 20l4.5-1 12-12a2.8 2.8 0 0 0-4-4l-12 12L4 20Z" /></svg></Button>
                    <Button className="m4-option-icon m4-option-remove" aria-label="Delete option" title="Delete option" disabled={locked} onClick={() => onDeleteOption(question.id, option.id)}><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5" /></svg></Button>
                </div>}
                {editable && editor?.type === 'option' && editor.questionId === question.id && editor.optionId === option.id && <OptionForm option={option} hasOtherCorrect={question.type !== "MULTI_CHOICE" && question.options.some(item => item.id !== option.id && item.correct)} busy={busy} onCancel={cancel} onSave={data => save(() => onUpdateOption(question.id, option.id, data))} />}
            </div>)}
            {editable && editor?.type === 'add' && editor.questionId === question.id && <OptionForm defaultOrder={nextOrder(question.options)} hasOtherCorrect={question.type !== "MULTI_CHOICE" && question.options.some(item => item.correct)} busy={busy} onCancel={cancel} onSave={data => save(() => onAddOption(question.id, data))} />}
        </article>)}
    </Card>;
}
