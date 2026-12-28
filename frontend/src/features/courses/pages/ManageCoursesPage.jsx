import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import Button from "../../../components/atoms/Button.jsx";
import CourseManagementLayout from "../components/templates/CourseManagementLayout.jsx";
import {
    archiveCourse as defaultArchive,
    listManageableCourses as defaultList,
    publishCourse as defaultPublish,
    softDeleteCourse as defaultDelete,
} from "../services/courseApi.js";
import { managementErrorMessage } from "../services/courseErrorMessages.js";

const PAGE_SIZE = 20;

// Page: /courses/manage (Step 20). Trainers see their own courses, admins every
// course (the server decides, through GET /api/v1/courses/manage).
// Each row shows the status and only the buttons that make sense for it:
//   DRAFT -> Publish, Delete | PUBLISHED -> Archive | ARCHIVED -> Delete
// After every successful change the list is loaded again from the server, so the
// page never guesses the new state. The API functions can be swapped in tests.
export default function ManageCoursesPage({
                                              isAdmin = false,
                                              listCourses = defaultList,
                                              publishCourse = defaultPublish,
                                              archiveCourse = defaultArchive,
                                              deleteCourse = defaultDelete,
                                              confirmDelete = (title) => window.confirm(`Delete "${title}"?`),
                                          }) {
    const [page, setPage] = useState(0);
    const [state, setState] = useState({ status: "loading", result: null });
    const [busyId, setBusyId] = useState(null);
    const [error, setError] = useState("");
    const [message, setMessage] = useState("");

    const load = useCallback(async (isCurrent = () => true) => {
        try {
            const result = await listCourses({ page, size: PAGE_SIZE });
            if (isCurrent()) setState({ status: "success", result });
        } catch {
            if (isCurrent()) setState({ status: "error", result: null });
        }
    }, [listCourses, page]);

    useEffect(() => {
        let current = true;
        setState({ status: "loading", result: null });
        load(() => current);
        return () => {
            current = false;
        };
    }, [load]);

    // Runs one change, shows the outcome, then refreshes the list.
    async function run(course, action, doneText) {
        setBusyId(course.id);
        setError("");
        setMessage("");
        try {
            await action(course.id);
            setMessage(`"${course.title}" ${doneText}.`);
            await load();
        } catch (failure) {
            setError(managementErrorMessage(failure));
        } finally {
            setBusyId(null);
        }
    }

    const actions = (
        <>
            <Link to="/courses/new">New course</Link>
            {isAdmin && <Link to="/courses/categories">Manage categories</Link>}
        </>
    );

    let body;
    if (state.status === "loading") {
        body = <p role="status">Loading courses...</p>;
    } else if (state.status === "error") {
        body = (
            <>
                <p role="alert">Courses could not be loaded.</p>
                <Button onClick={() => { setState({ status: "loading", result: null }); load(); }}>Retry</Button>
            </>
        );
    } else if (state.result.items.length === 0) {
        body = <p>You have no courses yet. Use "New course" to create one.</p>;
    } else {
        const { items, totalPages } = state.result;
        body = (
            <>
                <table>
                    <thead>
                        <tr><th>Title</th><th>Category</th><th>Trainer</th><th>Status</th><th>Actions</th></tr>
                    </thead>
                    <tbody>
                        {items.map((course) => {
                            const busy = busyId !== null;
                            return (
                                <tr key={course.id}>
                                    <td>{course.title}</td>
                                    <td>{course.category?.name ?? "None"}</td>
                                    <td>{course.trainer?.displayName ?? course.trainerId ?? "Not assigned"}</td>
                                    <td>{course.status}</td>
                                    <td>
                                        {/* Flex goes on an inner div: a flex <td> stops behaving like a table cell (row lines and background break). */}
                                        <div style={{ display: "flex", gap: "0.5rem", alignItems: "center" }}>
                                        <Link to={`/courses/${course.id}/edit`} aria-label={`Edit ${course.title}`}>Edit</Link>
                                        {course.status === "DRAFT" && (
                                            <Button disabled={busy} aria-label={`Publish ${course.title}`}
                                                    onClick={() => run(course, publishCourse, "was published")}>Publish</Button>
                                        )}
                                        {course.status === "PUBLISHED" && (
                                            <Button disabled={busy} aria-label={`Archive ${course.title}`}
                                                    onClick={() => run(course, archiveCourse, "was archived")}>Archive</Button>
                                        )}
                                        {course.status !== "PUBLISHED" && (
                                            <Button disabled={busy} aria-label={`Delete ${course.title}`}
                                                    onClick={() => confirmDelete(course.title) &&
                                                        run(course, deleteCourse, "was deleted")}>Delete</Button>
                                        )}
                                        </div>
                                    </td>
                                </tr>
                            );
                        })}
                    </tbody>
                </table>
                {totalPages > 1 && (
                    <p>
                        <Button disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</Button>{" "}
                        Page {page + 1} of {totalPages}{" "}
                        <Button disabled={page + 1 >= totalPages} onClick={() => setPage(page + 1)}>Next</Button>
                    </p>
                )}
            </>
        );
    }

    return (
        <CourseManagementLayout title="Manage courses" actions={actions} error={error} message={message}>
            {body}
        </CourseManagementLayout>
    );
}
