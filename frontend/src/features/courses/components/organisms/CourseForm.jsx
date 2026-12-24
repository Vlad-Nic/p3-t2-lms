import { useState } from "react";
import Button from "../../../../components/atoms/Button.jsx";

// Organism: the title / description / category form used to create or edit a course.
// It checks the same limits as the server (title required, max 200; description
// required) so most mistakes are caught before a request is sent.
// onSubmit receives { title, description, categoryId } with categoryId as an ID or null.
export default function CourseForm({ initialCourse, categories, onSubmit, submitLabel = "Save course", saving = false }) {
    const [title, setTitle] = useState(initialCourse?.title ?? "");
    const [description, setDescription] = useState(initialCourse?.description ?? "");
    const [categoryId, setCategoryId] = useState(
        initialCourse?.category ? String(initialCourse.category.id) : "");
    const [errors, setErrors] = useState({});

    function handleSubmit(event) {
        event.preventDefault();
        const found = {};
        if (!title.trim()) found.title = "Enter a title.";
        else if (title.trim().length > 200) found.title = "Keep the title under 200 characters.";
        if (!description.trim()) found.description = "Enter a description.";
        setErrors(found);
        if (Object.keys(found).length > 0) return;
        onSubmit({
            title: title.trim(),
            description: description.trim(),
            // UUIDs stay as text; only older numeric IDs are turned into numbers.
            categoryId: /^\d+$/.test(categoryId) ? Number(categoryId) : categoryId || null,
        });
    }

    return (
        <form onSubmit={handleSubmit} aria-label="Course details" noValidate>
            <p>
                <label htmlFor="course-title">Title</label><br />
                <input id="course-title" value={title} onChange={(event) => setTitle(event.target.value)}
                       aria-invalid={Boolean(errors.title)} />
                {errors.title && <span role="alert"> {errors.title}</span>}
            </p>
            <p>
                <label htmlFor="course-description">Description</label><br />
                <textarea id="course-description" rows={4} value={description}
                          onChange={(event) => setDescription(event.target.value)}
                          aria-invalid={Boolean(errors.description)} />
                {errors.description && <span role="alert"> {errors.description}</span>}
            </p>
            <p>
                <label htmlFor="course-category">Category</label><br />
                <select id="course-category" value={categoryId} onChange={(event) => setCategoryId(event.target.value)}>
                    <option value="">No category yet</option>
                    {categories.map((category) => (
                        <option key={category.id} value={String(category.id)}>{category.name}</option>
                    ))}
                </select>
            </p>
            <Button type="submit" disabled={saving}>{saving ? "Saving..." : submitLabel}</Button>
        </form>
    );
}
