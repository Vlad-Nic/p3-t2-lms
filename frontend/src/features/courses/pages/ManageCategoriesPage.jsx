import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import Button from "../../../components/atoms/Button.jsx";
import CourseManagementLayout from "../components/templates/CourseManagementLayout.jsx";
import CategoryForm from "../components/organisms/CategoryForm.jsx";
import {
    createCategory as defaultCreate,
    listCategories as defaultList,
    softDeleteCategory as defaultDelete,
    updateCategory as defaultUpdate,
} from "../services/courseApi.js";
import { managementErrorMessage } from "../services/courseErrorMessages.js";

// Page: /courses/categories (Step 20, admin only; the route and the server both check).
// Lists the active categories (A–Z from the server), lets the admin add one,
// rename one, or delete one. Deleting a category that a course still uses is
// refused by the server (409 CATEGORY_IN_USE) and the reason is shown.
// After each successful change the list is loaded again.
export default function ManageCategoriesPage({
                                                 listCategories = defaultList,
                                                 createCategory = defaultCreate,
                                                 updateCategory = defaultUpdate,
                                                 deleteCategory = defaultDelete,
                                                 confirmDelete = (name) => window.confirm(`Delete "${name}"?`),
                                             }) {
    const [state, setState] = useState({ status: "loading", items: [] });
    const [editingId, setEditingId] = useState(null);
    const [error, setError] = useState("");
    const [message, setMessage] = useState("");

    const load = useCallback(async (isCurrent = () => true) => {
        try {
            const result = await listCategories({ page: 0, size: 100 });
            if (isCurrent()) setState({ status: "success", items: result.items });
        } catch {
            if (isCurrent()) setState({ status: "error", items: [] });
        }
    }, [listCategories]);

    useEffect(() => {
        let current = true;
        load(() => current);
        return () => {
            current = false;
        };
    }, [load]);

    // Returns false on failure so CategoryForm keeps what was typed.
    async function run(action, doneText) {
        setError("");
        setMessage("");
        try {
            await action();
            setMessage(doneText);
            setEditingId(null);
            await load();
            return true;
        } catch (failure) {
            setError(managementErrorMessage(failure));
            return false;
        }
    }

    let body;
    if (state.status === "loading") {
        body = <p role="status">Loading categories...</p>;
    } else if (state.status === "error") {
        body = (
            <>
                <p role="alert">Categories could not be loaded.</p>
                <Button onClick={() => { setState({ status: "loading", items: [] }); load(); }}>Retry</Button>
            </>
        );
    } else {
        body = state.items.length === 0 ? <p>No categories yet.</p> : (
            <ul>
                {state.items.map((category) => (
                    <li key={category.id}>
                        {editingId === category.id ? (
                            <CategoryForm initialCategory={category} submitLabel="Save"
                                          onCancel={() => setEditingId(null)}
                                          onSubmit={(values) => run(() => updateCategory(category.id, values),
                                              `"${values.name}" was saved.`)} />
                        ) : (
                            <>
                                {category.name}{" "}
                                <Button aria-label={`Rename ${category.name}`} onClick={() => setEditingId(category.id)}>Rename</Button>{" "}
                                <Button aria-label={`Delete ${category.name}`}
                                        onClick={() => confirmDelete(category.name) &&
                                            run(() => deleteCategory(category.id), `"${category.name}" was deleted.`)}>
                                    Delete
                                </Button>
                            </>
                        )}
                    </li>
                ))}
            </ul>
        );
    }

    return (
        <CourseManagementLayout title="Manage categories" error={error} message={message}
                                actions={<Link to="/courses/manage">Back to courses</Link>}>
            <h2>Add a category</h2>
            <CategoryForm onSubmit={(values) => run(() => createCategory(values), `"${values.name}" was added.`)} />
            <h2>Categories</h2>
            {body}
        </CourseManagementLayout>
    );
}
