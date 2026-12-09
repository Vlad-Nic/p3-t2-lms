import { useState } from "react";
import Button from "../../../../components/atoms/Button.jsx";

// Molecule: one text box and an "Add objective" button.
// It only checks that the text isn't blank or too long (the server allows 1000
// characters), then hands the trimmed text to the page through onAdd.
// The text box is cleared only after onAdd succeeds, so nothing typed is lost on an error.
export default function CourseObjectiveField({ onAdd, disabled = false }) {
    const [text, setText] = useState("");
    const [error, setError] = useState("");

    async function handleSubmit(event) {
        event.preventDefault();
        const value = text.trim();
        if (!value) return setError("Enter an objective.");
        if (value.length > 1000) return setError("Keep the objective under 1000 characters.");
        setError("");
        if ((await onAdd(value)) !== false) setText("");
    }

    return (
        <form onSubmit={handleSubmit} aria-label="Add objective">
            <label htmlFor="new-objective">New objective</label>{" "}
            <input id="new-objective" value={text} disabled={disabled}
                   onChange={(event) => setText(event.target.value)} />{" "}
            <Button type="submit" disabled={disabled}>Add objective</Button>
            {error && <p role="alert">{error}</p>}
        </form>
    );
}
