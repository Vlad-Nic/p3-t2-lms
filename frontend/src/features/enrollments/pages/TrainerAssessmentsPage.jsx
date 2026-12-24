import TrainerResults from "../components/organisms/TrainerResults.jsx";
import { useEffect, useState } from "react";

import Button from "../../../components/atoms/Button.jsx";
import AssessmentDetails from "../components/organisms/AssessmentDetails.jsx";
import QuestionManagement from "../components/organisms/QuestionManagement.jsx";
import CourseSelector from "../components/molecules/CourseSelector.jsx";
import AssessmentCard from "../components/molecules/AssessmentCard.jsx";
import PageHeader from "../components/molecules/PageHeader.jsx";
import FeedbackMessage from "../components/molecules/FeedbackMessage.jsx";
import LoadingState from "../components/molecules/LoadingState.jsx";
import EmptyState from "../components/molecules/EmptyState.jsx";
import QuestionEditor from "../components/organisms/QuestionEditor.jsx";
import AssessmentForm from "../components/organisms/AssessmentForm.jsx";
import { courseDiscoveryApi } from "../services/courseDiscoveryApi.js";
import { assessmentService } from "../services/assessmentService.js";
import { demoCourses } from "../mocks/enrollmentMock.js";
import { USE_MOCK_API } from "../../../config/apiConfig.js";

import "../styles/m4-base.css";
import "../styles/my-learning.css";
import "../styles/assessments.css";
import "../styles/trainer-assessments.css";

function getErrorMessage(error, fallback) {
    const message = error?.message;

    return typeof message === "string"
        && message.trim() !== ""
        ? message
        : fallback;
}

export default function TrainerAssessmentsPage() {
    const [courseId, setCourseId] = useState(USE_MOCK_API ? 101 : null);
    const [courses, setCourses] = useState(USE_MOCK_API ? demoCourses : []);
    const [coursesLoading, setCoursesLoading] = useState(!USE_MOCK_API);
    const [coursesError, setCoursesError] = useState("");
    const [courseRetry, setCourseRetry] = useState(0);
    const [assessments, setAssessments] = useState([]);
    const [detail, setDetail] = useState(null);
    const [editing, setEditing] = useState(false);

    const [creationFormVersion, setCreationFormVersion] = useState(0);

    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState("");
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState("");
    const [message, setMessage] = useState("");

    async function loadAssessments() {
        const data =
            await assessmentService.getCourseAssessments(courseId);

        setAssessments(data);
    }

    async function loadAssessmentList() {
        setLoading(true);
        setLoadError("");
        setError("");
        setMessage("");
        setDetail(null);
        setAssessments([]);

        try {
            await loadAssessments();
        } catch (err) {
            setLoadError(
                getErrorMessage(
                    err,
                    "Unable to load assessments. Please try again."
                )
            );
        } finally {
            setLoading(false);
        }
    }

    useEffect(() => {
        if (USE_MOCK_API) return;
        let active = true;
        setCoursesLoading(true);
        setCoursesError("");
        courseDiscoveryApi.getTrainerCourses().then(data => {
            if (!active) return;
            setCourses(data);
            setCourseId(data[0]?.id ?? null);
        }).catch(err => {
            if (active) setCoursesError(getErrorMessage(err, "Unable to load assigned courses. Please try again."));
        }).finally(() => {
            if (active) setCoursesLoading(false);
        });
        return () => { active = false; };
    }, [courseRetry]);

    useEffect(() => {
        if (courseId === null) {
            setAssessments([]);
            setDetail(null);
            setLoadError("");
            setError("");
            setMessage("");
            setLoading(false);
            return;
        }

        loadAssessmentList();
    }, [courseId]);

    async function createAssessment(data) {
        if (
            courseId === null
            || busy
            || loading
            || loadError
        ) {
            return;
        }

        setBusy(true);
        setError("");
        setMessage("");

        try {
            const createdAssessment =
                await assessmentService.createAssessment(
                    courseId,
                    data
                );

            setAssessments(previous => [
                ...previous.filter(
                    assessment =>
                        assessment.id !== createdAssessment.id
                ),
                createdAssessment,
            ]);

            setCreationFormVersion(
                previous => previous + 1
            );

            setMessage(
                "Assessment draft created successfully."
            );

            try {
                const createdDetail =
                    await assessmentService.getAssessment(
                        createdAssessment.id
                    );

                setDetail(createdDetail);
            } catch (err) {
                const detailError = getErrorMessage(
                    err,
                    "Please try opening the assessment again."
                );

                setError(
                    "Assessment draft created, but its details could not be loaded. "
                    + detailError
                );
            }
        } catch (err) {
            setError(
                getErrorMessage(
                    err,
                    "Unable to create assessment. Please try again."
                )
            );
        } finally {
            setBusy(false);
        }
    }

    async function openAssessment(assessmentId) {
        setBusy(true);
        setError("");
        setMessage("");

        try {
            const data =
                await assessmentService.getAssessment(assessmentId);

            setDetail(data);
        } catch (err) {
            setError(
                getErrorMessage(
                    err,
                    "Unable to load assessment details. Please try again."
                )
            );
        } finally {
            setBusy(false);
        }
    }

    function syncAssessment(updated) {
        setDetail(previous => ({ ...previous, assessment: updated }));
        setAssessments(previous => previous.map(item => item.id === updated.id ? updated : item));
    }

    function sortByOrder(items) {
        return [...items].sort((a, b) => a.displayOrder - b.displayOrder || String(a.id).localeCompare(String(b.id)));
    }

    function changeQuestions(transform) {
        setDetail(previous => ({ ...previous, questions: sortByOrder(transform(previous.questions)) }));
    }

    function changeOptions(questionId, transform) {
        changeQuestions(questions => questions.map(question => question.id === questionId
            ? { ...question, options: sortByOrder(transform(question.options)) }
            : question));
    }

    async function mutateDraft(operation, success, fallback) {
        if (busy || detail?.assessment.status !== "DRAFT") return false;
        setBusy(true);
        setError("");
        setMessage("");
        try {
            await operation();
            setMessage(success);
            return true;
        } catch (err) {
            setError(getErrorMessage(err, fallback));
            return false;
        } finally {
            setBusy(false);
        }
    }

    async function updateAssessment(data) {
        const saved = await mutateDraft(async () => {
            const updated = await assessmentService.updateAssessment(detail.assessment.id, data);
            syncAssessment(updated);
        }, "Assessment updated successfully.", "Unable to update assessment. Please try again.");
        if (saved) setEditing(false);
    }

    async function deleteAssessment() {
        if (busy || detail?.assessment.status !== "DRAFT" || !window.confirm("Delete this assessment?")) return;
        await mutateDraft(async () => {
            const id = detail.assessment.id;
            await assessmentService.deleteAssessment(id);
            setAssessments(previous => previous.filter(item => item.id !== id));
            setDetail(null);
            setEditing(false);
        }, "Assessment deleted successfully.", "Unable to delete assessment. Please try again.");
    }

    function updateQuestion(id, data) {
        return mutateDraft(async () => {
            const current = detail.questions.find(q => q.id === id);
            const updated = await assessmentService.updateQuestion(id, USE_MOCK_API ? data : { ...current, ...data });
            changeQuestions(questions => questions.map(question => question.id === id
                ? (USE_MOCK_API ? { ...question, ...updated, options: question.options } : updated) : question));
        }, "Question updated successfully.", "Unable to update question. Please try again.");
    }

    function approveQuestion(id) {
        return mutateDraft(async () => {
            const updated = await assessmentService.approveQuestion(id);
            changeQuestions(questions => questions.map(q => q.id === id ? updated : q));
        }, "Question approved successfully.", "Unable to approve question.");
    }

    function deleteQuestion(id) {
        if (!window.confirm("Delete this question and its options?")) return;
        return mutateDraft(async () => {
            await assessmentService.deleteQuestion(id);
            changeQuestions(questions => questions.filter(question => question.id !== id));
        }, "Question deleted successfully.", "Unable to delete question. Please try again.");
    }

    async function saveOptions(questionId, transform) {
        const question = detail.questions.find(q => q.id === questionId);
        const updated = await assessmentService.updateQuestion(questionId, { ...question, options: transform(question.options) });
        changeQuestions(questions => questions.map(q => q.id === questionId ? updated : q));
    }

    function addOption(questionId, data) {
        return mutateDraft(async () => {
            if (!USE_MOCK_API) return saveOptions(questionId, options => [...options, data]);
            const option = await assessmentService.addOption(questionId, data);
            changeOptions(questionId, options => [...options, option]);
        }, "Option added successfully.", "Unable to add option. Please try again.");
    }

    function updateOption(questionId, optionId, data) {
        return mutateDraft(async () => {
            if (!USE_MOCK_API) return saveOptions(questionId, options => options.map(o => o.id === optionId ? { ...o, ...data } : o));
            const option = await assessmentService.updateOption(optionId, data);
            changeOptions(questionId, options => options.map(item => item.id === optionId ? option : item));
        }, "Option updated successfully.", "Unable to update option. Please try again.");
    }

    function deleteOption(questionId, optionId) {
        if (!window.confirm("Delete this answer option?")) return;
        return mutateDraft(async () => {
            if (!USE_MOCK_API) return saveOptions(questionId, options => options.filter(o => o.id !== optionId));
            await assessmentService.deleteOption(optionId);
            changeOptions(questionId, options => options.filter(item => item.id !== optionId));
        }, "Option deleted successfully.", "Unable to delete option. Please try again.");
    }

    async function addQuestion(data) {
        if (busy || detail?.assessment.status !== "DRAFT") return false;
        setBusy(true);
        setError("");
        setMessage("");
        try {
            const question = await assessmentService.addQuestion(detail.assessment.id, {
                ...(!USE_MOCK_API ? { options: data.options, type: data.type } : {}),
                questionText: data.questionText,
                points: data.points,
                displayOrder: Math.max(0, ...detail.questions.map(item => item.displayOrder)) + 1,
            });
            if (!USE_MOCK_API) {
                changeQuestions(questions => [...questions, question]);
                setMessage("Question added successfully.");
                return true;
            }
            changeQuestions(questions => [...questions, { ...question, options: [] }]);
            try {
                for (const input of data.options) {
                    const option = await assessmentService.addOption(question.id, input);
                    changeOptions(question.id, options => [...options, option]);
                }
                setMessage("Question added successfully.");
            } catch (err) {
                setMessage("Question created successfully.");
                setError("Question created, but not all options were saved. Use Add option to repair the question. " + getErrorMessage(err, "Option request failed."));
            }
            return true;
        } catch (err) {
            setError(getErrorMessage(err, "Unable to add question. Please try again."));
            return false;
        } finally {
            setBusy(false);
        }
    }

    async function changeStatus(action) {
        const status = detail?.assessment.status;
        if (busy || editing || (action === "publish" ? status !== "DRAFT" : status !== "PUBLISHED")) return;
        if (!window.confirm(`Are you sure you want to ${action} this assessment?`)) return;
        setBusy(true);
        setError("");
        setMessage("");
        try {
            const id = detail.assessment.id;
            const updated = action === "publish"
                ? await assessmentService.publishAssessment(id)
                : await assessmentService.closeAssessment(id);
            syncAssessment(updated);
            setMessage(action === "publish" ? "Assessment published successfully." : "Assessment closed successfully.");
        } catch (err) {
            setError(getErrorMessage(err, "Unable to update assessment status. Please try again."));
        } finally {
            setBusy(false);
        }
    }

    function backToList() {
        setEditing(false);
        setDetail(null);
        setError("");
        setMessage("");
    }

    return (
        <main className="m4-theme m4-page">

            <header className="m4-page-header">
                <p className="m4-eyebrow">
                    FIELDWORK / TRAINER WORKSPACE
                </p>

                <PageHeader
                    title="Manage assessments."
                    description="Create assessments and evaluate learner understanding."
                />

                {USE_MOCK_API && <p className="m4-enrollment-date">
                    Preview mode — simulated assessment service
                </p>}
            </header>

            {error && (
                <FeedbackMessage
                    type="error"
                    message={error}
                    className="m4-trainer-feedback"
                />
            )}

            {message && (
                <FeedbackMessage
                    type="success"
                    message={message}
                    className="m4-trainer-feedback"
                />
            )}

            {coursesLoading ? <LoadingState message="Loading assigned courses..." /> : coursesError ? <div className="m4-card">
                <FeedbackMessage type="error" message={coursesError} />
                <Button className="m4-button-secondary" onClick={() => setCourseRetry(n => n + 1)}>Retry courses</Button>
            </div> : !USE_MOCK_API && courses.length === 0 ? <EmptyState title="No assigned courses." description="Ask your administrator to assign a course before creating assessments." /> : detail ? (
                <div className="m4-trainer-workspace">

                    <Button
                        className="m4-button-secondary"
                        disabled={busy}
                        onClick={backToList}
                    >
                        Back to assessments
                    </Button>

                    <AssessmentDetails detail={detail} busy={busy} editing={editing}
                        onEdit={() => { setEditing(true); setError(""); setMessage(""); }}
                        onCancel={() => { setEditing(false); setError(""); }}
                        onUpdate={updateAssessment} onDelete={deleteAssessment} onStatus={changeStatus} />

                    {detail.assessment.status !== "DRAFT" && <TrainerResults key={`results-${detail.assessment.id}`} detail={detail} busy={busy} />}

                    <QuestionManagement key={`questions-${detail.assessment.id}`} questions={detail.questions}
                        editable={detail.assessment.status === "DRAFT" && !editing} busy={busy}
                        onUpdateQuestion={updateQuestion} onDeleteQuestion={deleteQuestion}
                        onApproveQuestion={USE_MOCK_API ? undefined : approveQuestion}
                        onAddOption={addOption} onUpdateOption={updateOption} onDeleteOption={deleteOption} />

                    {detail.assessment.status === "DRAFT" && !editing && (
                        <QuestionEditor
                            onSave={addQuestion}
                            enableMultiple={!USE_MOCK_API}
                            busy={busy}
                        />
                    )}
                </div>
            ) : (
                <>
                    <div className="m4-card m4-trainer-course-selection">
                        <CourseSelector
                            courses={courses}
                            value={courseId}
                            onChange={setCourseId}
                            disabled={busy || loading}
                        />
                    </div>

                    <div className="m4-trainer-grid">

                        <AssessmentForm
                            key={`${courseId}-${creationFormVersion}`}
                            onSubmit={createAssessment}
                            busy={busy}
                            disabled={
                                loading
                                || courseId === null
                                || Boolean(loadError)
                            }
                        />

                        <section className="m4-card m4-trainer-assessment-list">
                            <h2>Course assessments</h2>

                            {loading ? (
                                <LoadingState message="Loading assessments..." />
                            ) : courseId === null ? (
                                <EmptyState
                                    title="Select a course."
                                    description="Choose a course to view and manage its assessments."
                                />
                            ) : loadError ? (
                                <div className="m4-trainer-load-failure">
                                    <FeedbackMessage
                                        type="error"
                                        message={loadError}
                                    />

                                    <Button
                                        className="m4-button-secondary"
                                        onClick={loadAssessmentList}
                                    >
                                        Try again
                                    </Button>
                                </div>
                            ) : assessments.length === 0 ? (
                                <EmptyState
                                    title="No assessments yet."
                                    description="Create an assessment draft to get started."
                                />
                            ) : (
                                <div className="m4-trainer-assessment-cards">
                                    {assessments.map(assessment => (
                                        <AssessmentCard
                                            key={assessment.id}
                                            assessment={assessment}
                                            onViewDetails={openAssessment}
                                            busy={busy}
                                        />
                                    ))}
                                </div>
                            )}
                        </section>
                    </div>
                </>
            )}
        </main>
    );
}
