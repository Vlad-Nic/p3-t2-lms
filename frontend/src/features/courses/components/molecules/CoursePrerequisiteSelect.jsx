import { useState } from "react";
import Button from "../../../../components/atoms/Button.jsx";

// Molecule: a drop-down of courses that can become prerequisites, plus an
// "Add prerequisite" button. The page decides which courses are offered
// (it removes this course and ones already added); the server still checks loops.
export default function CoursePrerequisiteSelect({ options, onAdd, disabled = false }) {
    const [selected, setSelected] = useState("");

    async function handleSubmit(event) {
        event.preventDefault();
        if (!selected) return;
        if ((await onAdd(selected)) !== false) setSelected("");
    }

    return (
        <form onSubmit={handleSubmit} aria-label="Add prerequisite">
            <label htmlFor="new-prerequisite">Prerequisite course</label>{" "}
            <select id="new-prerequisite" value={selected} disabled={disabled}
                    onChange={(event) => setSelected(event.target.value)}>
                <option value="">Choose a course</option>
                {options.map((course) => (
                    <option key={course.id} value={String(course.id)}>{course.title}</option>
                ))}
            </select>{" "}
            <Button type="submit" disabled={disabled || !selected}>Add prerequisite</Button>
        </form>
    );
}
