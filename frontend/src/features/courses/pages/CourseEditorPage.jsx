import { useCallback, useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import Button from "../../../components/atoms/Button.jsx";
import CourseManagementLayout from "../components/templates/CourseManagementLayout.jsx";
import CourseForm from "../components/organisms/CourseForm.jsx";
import CourseObjectiveField from "../components/molecules/CourseObjectiveField.jsx";
import CoursePrerequisiteSelect from "../components/molecules/CoursePrerequisiteSelect.jsx";
import * as courseApi from "../services/courseApi.js";
import { managementErrorMessage } from "../services/courseErrorMessages.js";

// Page: /courses/new and /courses/:courseId/edit (Step 20).
//  - New course: only the details form. Saving creates a DRAFT and opens its edit page.
//  - Edit: the details form, then the objectives and prerequisites lists, and
//    (admin only) the trainer assignment.
// Every change returns, or is followed by, a fresh copy of the course from the
// server, so what is shown is always what was saved.
// `api` can be replaced in tests; by default it is the real courseApi.
export default function CourseEditorPage({ courseId, isAdmin = false, api = courseApi }) {
    const navigate = useNavigate();
    const isNew = courseId === undefined;
    const [categories, setCategories] = useState([]);
    const [catalogue, setCatalogue] = useState([]);
    const [state, setState] = useState({ status: isNew ? "success" : "loading", course: null });
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const [message, setMessage] = useState("");
    const [trainerId, setTrainerId] = useState("");

    // Categories for the drop-down and published courses for the prerequisite list.
    // 100 is the server's page-size limit. If these fail, the page still works without them.
    useEffect(() => {
        let current = true;
        api.listCategories({ page: 0, size: 100 })
            .then((result) => current && setCategories(result.items))
            .catch(() => current && setError("Categories could not be loaded."));
        if (!isNew) {
            api.searchCoursesPage({ page: 0, size: 100 })
                .then((result) => current && setCatalogue(result.items))
                .catch(() => current && setCatalogue([]));
        }
        return () => {
            current = false;
        };
    }, [api, isNew]);

    const reload = useCallback(async (isCurrent = () => true) => {
        try {
            const course = await api.getCourse(courseId);
            if (isCurrent()) setState({ status: "success", course });
        } catch (failure) {
            if (isCurrent()) setState({ status: "error", course: null, message: managementErrorMessage(failure) });
        }
    }, [api, courseId]);

    useEffect(() => {
        if (isNew) return undefined;
        let current = true;
        reload(() => current);
        return () => {
            current = false;
        };
    }, [isNew, reload]);

    // Runs one change. `apply` returns the updated course, or nothing (then reload).
    // Returns false on failure so the small forms keep what the user typed.
    async function change(apply, doneText) {
        setSaving(true);
        setError("");
        setMessage("");
        try {
            const updated = await apply();
            if (updated) setState({ status: "success", course: updated });
            else await reload();
            setMessage(doneText);
            return true;
        } catch (failure) {
            setError(managementErrorMessage(failure));
            return false;
        } finally {
            setSaving(false);
        }
    }

    async function handleDetails(values) {
        if (isNew) {
            setSaving(true);
            setError("");
            try {
                const created = await api.createCourse(values);
                navigate(`/courses/${created.id}/edit`);
            } catch (failure) {
                setError(managementErrorMessage(failure));
                setSaving(false);
            }
            return;
        }
        // course-service replaces the whole course: send the version last read (to
        // detect two people editing) and keep the level, which this form doesn't edit.
        const { version, level } = state.course;
        await change(() => api.updateCourse(courseId, { ...values, version, level }), "Course details saved.");
    }

    const backLink = <Link to="/courses/manage">Back to my courses</Link>;

    if (state.status === "loading") {
        return <CourseManagementLayout title="Edit course" actions={backLink}><p role="status">Loading course...</p></CourseManagementLayout>;
    }
    if (state.status === "error") {
        return <CourseManagementLayout title="Edit course" actions={backLink} error={state.message} />;
    }

    const course = state.course;
    if (isNew) {
        return (
            <CourseManagementLayout title="New course" actions={backLink} error={error}>
                <p>The course starts as a draft.</p>
                <CourseForm categories={categories} onSubmit={handleDetails} submitLabel="Create course" saving={saving} />
            </CourseManagementLayout>
        );
    }

    // course-service has no objectives, prerequisites or trainer assignment yet,
    // so those sections are hidden when the course has no objectives list.
    const hasExtras = Array.isArray(course.objectives);
    const objectives = course.objectives ?? [];
    const prerequisites = course.prerequisites ?? [];
    // Offer only other courses that are not already prerequisites.
    const taken = new Set(prerequisites.map((item) => String(item.id)));
    const options = catalogue.filter((item) => String(item.id) !== String(course.id) && !taken.has(String(item.id)));

    return (
        <CourseManagementLayout title={`Edit: ${course.title}`} actions={backLink} error={error} message={message}>
            <p>Status: <strong>{course.status}</strong></p>
            <CourseForm key={course.id} initialCourse={course} categories={categories}
                        onSubmit={handleDetails} saving={saving} />

            {hasExtras && (<>
            <h2>Objectives</h2>
            {objectives.length === 0 ? <p>No objectives yet. A course needs one before it can be published.</p> : (
                <ol>
                    {objectives.map((objective) => (
                        <li key={objective.id}>
                            {objective.text}{" "}
                            <Button disabled={saving} aria-label={`Remove objective ${objective.position}`}
                                    onClick={() => change(() => api.removeObjective(courseId, objective.id), "Objective removed.")}>
                                Remove
                            </Button>
                        </li>
                    ))}
                </ol>
            )}
            <CourseObjectiveField disabled={saving}
                                  onAdd={(text) => change(() => api.addObjective(courseId, text), "Objective added.")} />

            <h2>Prerequisites</h2>
            {prerequisites.length === 0 ? <p>No prerequisites.</p> : (
                <ul>
                    {prerequisites.map((item) => (
                        <li key={item.id}>
                            {item.title}{" "}
                            <Button disabled={saving} aria-label={`Remove prerequisite ${item.title}`}
                                    onClick={() => change(() => api.removePrerequisite(courseId, item.id), "Prerequisite removed.")}>
                                Remove
                            </Button>
                        </li>
                    ))}
                </ul>
            )}
            <CoursePrerequisiteSelect options={options} disabled={saving}
                                      onAdd={(id) => change(() => api.addPrerequisite(courseId, id), "Prerequisite added.")} />

            <h2>Trainer</h2>
            <p>{course.trainer ? course.trainer.displayName : "No trainer assigned yet."}</p>
            {/* Only an admin can choose the trainer; the server also enforces this. */}
            {isAdmin && (
                <form aria-label="Assign trainer" onSubmit={async (event) => {
                    event.preventDefault();
                    if (!/^[1-9]\d*$/.test(trainerId.trim())) return setError("Enter the trainer's user ID number.");
                    if (await change(() => api.assignTrainer(courseId, trainerId.trim()), "Trainer assigned.")) setTrainerId("");
                }}>
                    <label htmlFor="trainer-id">Trainer user ID</label>{" "}
                    <input id="trainer-id" inputMode="numeric" value={trainerId}
                           onChange={(event) => setTrainerId(event.target.value)} />{" "}
                    <Button type="submit" disabled={saving}>Assign trainer</Button>
                </form>
            )}
            </>)}
        </CourseManagementLayout>
    );
}
