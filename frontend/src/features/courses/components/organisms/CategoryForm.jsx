import { useState } from "react";
import Button from "../../../../components/atoms/Button.jsx";

// Organism: name + optional description for a category (admin only).
// Limits match the server: name required, max 100; description max 1000.
// The form clears itself after a successful create (onSubmit resolves to anything but false).
export default function CategoryForm({ initialCategory, onSubmit, onCancel, submitLabel = "Add category" }) {
    const [name, setName] = useState(initialCategory?.name ?? "");
    const [description, setDescription] = useState(initialCategory?.description ?? "");
    const [error, setError] = useState("");
    const idPrefix = initialCategory ? `category-${initialCategory.id}` : "category-new";

    async function handleSubmit(event) {
        event.preventDefault();
        const trimmed = name.trim();
        if (!trimmed) return setError("Enter a category name.");
        if (trimmed.length > 100) return setError("Keep the name under 100 characters.");
        if (description.trim().length > 1000) return setError("Keep the description under 1000 characters.");
        setError("");
        const ok = await onSubmit({ name: trimmed, description: description.trim() || null });
        if (ok !== false && !initialCategory) {
            setName("");
            setDescription("");
        }
    }

    return (
        <form onSubmit={handleSubmit} aria-label={initialCategory ? `Edit ${initialCategory.name}` : "New category"} noValidate>
            <label htmlFor={`${idPrefix}-name`}>Name</label>{" "}
            <input id={`${idPrefix}-name`} value={name} onChange={(event) => setName(event.target.value)} />{" "}
            <label htmlFor={`${idPrefix}-description`}>Description</label>{" "}
            <input id={`${idPrefix}-description`} value={description}
                   onChange={(event) => setDescription(event.target.value)} />{" "}
            <Button type="submit">{submitLabel}</Button>
            {onCancel && <> <Button onClick={onCancel}>Cancel</Button></>}
            {error && <p role="alert">{error}</p>}
        </form>
    );
}
