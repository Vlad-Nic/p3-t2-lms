import { useId } from "react";

export default function CourseSearchBar({ value, onChange }) {
    const inputId = useId();

    return (
        <div>
            <label htmlFor={inputId}>Search courses</label>
            <input
                id={inputId}
                type="search"
                value={value}
                onChange={(event) => onChange(event.target.value)}
            />
            <button
                type="button"
                disabled={value.length === 0}
                onClick={() => onChange("")}
            >
                Clear search
            </button>
        </div>
    );
}