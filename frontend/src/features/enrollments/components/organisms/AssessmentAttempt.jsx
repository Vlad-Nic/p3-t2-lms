
import { useState } from "react";
import ProgressBar from "../atoms/ProgressBar.jsx";
import Button from "../../../../components/atoms/Button.jsx";

export default function AssessmentAttempt({
    detail,
    onSubmit,
    onCancel,
    busy
}) {
    const [questionIndex, setQuestionIndex] = useState(0);
    const [answers, setAnswers] = useState({});

    const questions = detail.questions;
    const question = questions[questionIndex];

    const isAnswered = id => Array.isArray(answers[id]) ? answers[id].length > 0 : answers[id] !== undefined;
    const answeredCount = questions.filter(q => isAnswered(q.id)).length;
    const allAnswered = answeredCount === questions.length;

    if (!question) return <p>No questions available.</p>;

    const multiple = question.type === "MULTI_CHOICE";
    const selected = id => multiple ? (answers[question.id] ?? []).includes(id) : answers[question.id] === id;

    function selectAnswer(optionId) {
        if (busy) return;
        setAnswers(previous => ({
            ...previous,
            [question.id]: multiple
                ? (previous[question.id] ?? []).includes(optionId)
                    ? previous[question.id].filter(id => id !== optionId)
                    : [...(previous[question.id] ?? []), optionId]
                : optionId
        }));
    }

    function handleSubmit() {
        if (!allAnswered || busy) {
            return;
        }

        const submission = questions.map(q => ({
            questionId: q.id,
            ...(q.type === "MULTI_CHOICE" ? { selectedOptionIds: answers[q.id] } : { selectedOptionId: answers[q.id] })
        }));

        onSubmit(submission);
    }

    return (
        <section className="m4-assessment-workspace">

            <div className="m4-attempt-header">
                <span>
                    Question {questionIndex + 1} of {questions.length}
                </span>

                <span>
                    {answeredCount} of {questions.length} answered
                </span>
            </div>

            <ProgressBar value={answeredCount} max={questions.length} label="Assessment progress" />

            <div className="m4-question-navigation">
                {questions.map((q, index) => (
                    <button
                        key={q.id}
                        type="button"
                        disabled={busy}
                        className={
                            "m4-question-number" +
                            (isAnswered(q.id)
                                ? " m4-question-answered" : "") +
                            (index === questionIndex
                                ? " m4-question-current" : "")
                        }
                        aria-label={`Question ${index + 1}`}
                        aria-current={
                            index === questionIndex ? "step" : undefined
                        }
                        onClick={() => setQuestionIndex(index)}
                    >
                        {index + 1}
                    </button>
                ))}
            </div>

            <div className="m4-card m4-question-card">

                <p className="m4-eyebrow">
                    QUESTION {questionIndex + 1} · {question.points} POINTS
                </p>

                <fieldset disabled={busy}>
                    <legend>{question.questionText}</legend>
                    {multiple && <p>Select all correct answers.</p>}

                    <div className="m4-option-list">
                        {question.options.map(option => (
                            <label
                                key={option.id}
                                className={
                                    "m4-answer-option" +
                                    (selected(option.id)
                                        ? " m4-answer-selected" : "")
                                }
                            >
                                <input
                                    type={multiple ? "checkbox" : "radio"}
                                    name={`question-${question.id}`}
                                    checked={
                                        selected(option.id)
                                    }
                                    onChange={() =>
                                        selectAnswer(option.id)
                                    }
                                />

                                <span>{option.optionText}</span>
                            </label>
                        ))}
                    </div>
                </fieldset>
            </div>

            <div className="m4-attempt-actions">
                <Button
                    className="m4-button-secondary"
                    disabled={busy || questionIndex === 0}
                    onClick={() =>
                        setQuestionIndex(index => index - 1)
                    }
                >
                    Previous
                </Button>

                {questionIndex < questions.length - 1 ? (
                    <Button
                        className="m4-button-primary"
                        disabled={busy}
                        onClick={() =>
                            setQuestionIndex(index => index + 1)
                        }
                    >
                        Next question
                    </Button>
                ) : (
                    <Button
                        className="m4-button-primary"
                        disabled={busy || !allAnswered}
                        onClick={handleSubmit}
                    >
                        {busy ? "Submitting..." : "Submit assessment"}
                    </Button>
                )}
            </div>

            {!allAnswered && (
                <p className="m4-enrollment-date">
                    Answer every question before submitting.
                </p>
            )}

            <Button
                className="m4-button-secondary"
                disabled={busy}
                onClick={onCancel}
            >
                Exit assessment
            </Button>
        </section>
    );
}
