import { useId } from "react";

// The select is the main control. Step 25 adds quick-pick "chips" (from the
// design): one button per category. aria-pressed tells screen readers which
// one is on; pressing the selected chip again shows all categories.
export default function CourseFilters({ categories, value, onChange }) {
    const selectId = useId();

    return (
        <div>
            <label htmlFor={selectId}>Category</label>
            <select
                id={selectId}
                value={value}
                onChange={(event) => onChange(event.target.value)}
            >
                <option value="">All categories</option>
                {categories.map((category) => (
                    <option key={category.id} value={String(category.id)}>
                        {category.name}
                    </option>
                ))}
            </select>
            {categories.length > 0 && (
                <ul className="m2-chips" aria-label="Quick category filters">
                    {categories.map((category) => {
                        const id = String(category.id);
                        const selected = value === id;
                        return (
                            <li key={category.id}>
                                <button
                                    type="button"
                                    className="m2-chip"
                                    aria-pressed={selected}
                                    onClick={() => onChange(selected ? "" : id)}
                                >
                                    {category.name}
                                </button>
                            </li>
                        );
                    })}
                </ul>
            )}
        </div>
    );
}
