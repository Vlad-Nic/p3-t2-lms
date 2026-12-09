
import { useId, useRef, useState } from "react";
import Button from "../../../../components/atoms/Button.jsx";

const initialOptions = () => Array.from({ length: 4 }, (_, id) => ({ id, text: "" }));

export default function QuestionEditor({ onSave, busy }) {
    const radioName = useId();
    const [questionText, setQuestionText] = useState("");
    const [points, setPoints] = useState(10);
    const [options, setOptions] = useState(initialOptions);
    const [correctId, setCorrectId] = useState(0);
    const nextId = useRef(4);

    function updateOption(id, value) {
        setOptions(previous =>
            previous.map(option =>
                option.id === id ? { ...option, text: value } : option
            )
        );
    }

    function addOption() {
        if (busy) return;
        const id = nextId.current++;
        setOptions(previous => [...previous, { id, text: "" }]);
    }

    function removeOption(id) {
        if (busy || options.length <= 2) return;
        setOptions(previous => previous.filter(option => option.id !== id));
        if (correctId === id) setCorrectId(null);
    }

    async function handleSubmit(event) {
        event.preventDefault();
        if (busy || !valid) return;

        const saved = await onSave({
            questionText: questionText.trim(),
            points: Number(points),
            options: options.map((option, index) => ({
                optionText: option.text.trim(),
                correct: option.id === correctId,
                displayOrder: index + 1
            }))
        });

        if (saved) {
            setQuestionText("");
            setPoints(10);
            setOptions(initialOptions());
            nextId.current = 4;
            setCorrectId(0);
        }
    }

    const valid =
        questionText.trim() !== "" &&
        Number.isInteger(Number(points)) &&
        Number(points) > 0 &&
        Number(points) <= 2147483647 &&
        options.length >= 2 &&
        options.some(option => option.id === correctId) &&
        options.every(option => option.text.trim() !== "");

    return (
        <form
            className="m4-card m4-editor-form"
            onSubmit={handleSubmit}
        >
            <h2>Add a question</h2>

            <label>
                Question text
                <textarea
                    required
                    disabled={busy}
                    rows={3}
                    value={questionText}
                    onChange={event =>
                        setQuestionText(event.target.value)
                    }
                />
            </label>

            <label>
                Points
                <input
                    type="number"
                    min={1}
                    max={2147483647}
                    disabled={busy}
                    step={1}
                    required
                    value={points}
                    onChange={event =>
                        setPoints(event.target.value)
                    }
                />
            </label>

            <fieldset disabled={busy}>
                <legend>Answer options</legend>

                <p className="m4-page-description">
                    Select the radio button beside the correct answer.
                </p>

                {options.map((option, index) => (
                    <div
                        className="m4-option-editor"
                        key={option.id}
                    >
                        <input
                            type="radio"
                            name={radioName}
                            aria-label={`Option ${index + 1} is correct`}
                            checked={correctId === option.id}
                            onChange={() => setCorrectId(option.id)}
                        />

                        <input
                            type="text"
                            required
                            aria-label={`Option ${index + 1}`}
                            placeholder={`Option ${index + 1}`}
                            value={option.text}
                            onChange={event =>
                                updateOption(option.id, event.target.value)
                            }
                        />
                        <Button
                            type="button"
                            className="m4-option-icon m4-option-remove"
                            aria-label={`Remove option ${index + 1}`}
                            title={options.length <= 2 ? "At least two options are required" : `Remove option ${index + 1}`}
                            disabled={busy || options.length <= 2}
                            onClick={() => removeOption(option.id)}
                        >
                            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
                                <path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5" />
                            </svg>
                        </Button>
                    </div>
                ))}
                <Button
                    type="button"
                    className="m4-option-icon m4-option-add"
                    disabled={busy}
                    onClick={addOption}
                >
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
                        <path d="M12 5v14M5 12h14" />
                    </svg>
                    Add option field
                </Button>
                {correctId === null && (
                    <p className="m4-page-description" role="status">Select a correct answer before saving.</p>
                )}
            </fieldset>

            <Button
                type="submit"
                className="m4-button-primary"
                disabled={busy || !valid}
            >
                {busy ? "Saving..." : "Add question"}
            </Button>
        </form>
    );
}
