import React, { useEffect, useRef, useState } from "react";
import { useAuth } from "../features/identity/auth/AuthContext.jsx";
import { listManageableCourses } from "../features/courses/services/courseApi";
import {
  getCourseContent,
  createModule,
  addLesson,
  addResource,
  updateModule,
  deleteModule,
  updateLesson,
  deleteLesson,
} from "../services/contentService";

function TrainerContentManagerPage() {
  const { user } = useAuth();
  const currentUserId = user?.id;

  const [ownedCourses, setOwnedCourses] = useState([]);
  const [selectedCourseId, setSelectedCourseId] = useState("");
  const [modules, setModules] = useState([]);

  const [coursesLoading, setCoursesLoading] = useState(true);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [successMessage, setSuccessMessage] = useState("");

  const [moduleForm, setModuleForm] = useState({
    title: "",
    description: "",
  });

  const [lessonForms, setLessonForms] = useState({});
  const [resourceForms, setResourceForms] = useState({});

  const [editingModuleId, setEditingModuleId] = useState(null);
  const [editingModuleForm, setEditingModuleForm] = useState({
    title: "",
    description: "",
  });

  const [editingLessonId, setEditingLessonId] = useState(null);
  const [editingLessonForm, setEditingLessonForm] = useState({
    title: "",
    description: "",
    required: true,
  });

  const selectedCourseIdRef = useRef("");
  const latestContentRequestRef = useRef(0);

  const resetTransientState = () => {
    setModules([]);
    setModuleForm({
      title: "",
      description: "",
    });
    setLessonForms({});
    setResourceForms({});
    setEditingModuleId(null);
    setEditingModuleForm({
      title: "",
      description: "",
    });
    setEditingLessonId(null);
    setEditingLessonForm({
      title: "",
      description: "",
      required: true,
    });
    setSuccessMessage("");
    setError("");
  };
  
  const normalizeCollection = (result) => {
    if (Array.isArray(result)) return result;
    if (Array.isArray(result?.content)) return result.content;
    if (Array.isArray(result?.items)) return result.items;
    if (Array.isArray(result?.data)) return result.data;
    return [];
  };

  const normalizeCourses = (result) => {
    if (Array.isArray(result)) return result;
    if (Array.isArray(result?.items)) return result.items;
    if (Array.isArray(result?.data)) return result.data;
    if (Array.isArray(result?.content)) return result.content;
    return [];
  };

  const isCurrentContentRequest = (courseId, requestId) =>
    selectedCourseIdRef.current === String(courseId) &&
    latestContentRequestRef.current === requestId;

  const loadOwnedCourses = async () => {
    try {
      setCoursesLoading(true);
      setError("");

      const result = await listManageableCourses();
      const courses = normalizeCourses(result);

      setOwnedCourses(courses);

      if (courses.length > 0) {
        const firstCourseId = String(courses[0].id);
        selectedCourseIdRef.current = firstCourseId;
        setSelectedCourseId(firstCourseId);
      } else {
        selectedCourseIdRef.current = "";
        setSelectedCourseId("");
      }
    } catch (err) {
      setOwnedCourses([]);
      selectedCourseIdRef.current = "";
      setSelectedCourseId("");
      setError(err.message || "Failed to load manageable courses.");
    } finally {
      setCoursesLoading(false);
    }
  };

  const loadContent = async (courseId) => {
    const normalizedCourseId = String(courseId || "");

    if (!normalizedCourseId) {
      setModules([]);
      setLoading(false);
      return;
    }

    if (selectedCourseIdRef.current !== normalizedCourseId) {
      return;
    }

    const requestId = latestContentRequestRef.current + 1;
    latestContentRequestRef.current = requestId;

    setLoading(true);
    setError("");

    try {
      const content = await getCourseContent(normalizedCourseId);

      if (!isCurrentContentRequest(normalizedCourseId, requestId)) {
        return;
      }

      setModules(content);
      setError("");
    } catch (err) {
      if (!isCurrentContentRequest(normalizedCourseId, requestId)) {
        return;
      }

      setModules([]);
      setError(err.message || "Failed to load course content.");
    } finally {
      if (isCurrentContentRequest(normalizedCourseId, requestId)) {
        setLoading(false);
      }
    }
  };

  useEffect(() => {
    loadOwnedCourses();
  }, []);

  useEffect(() => {
    selectedCourseIdRef.current = String(selectedCourseId || "");

    if (selectedCourseId) {
      loadContent(selectedCourseId);
    } else {
      setModules([]);
      setLoading(false);
    }
  }, [selectedCourseId]);

  const handleCourseChange = (e) => {
    const nextCourseId = String(e.target.value);
    selectedCourseIdRef.current = nextCourseId;
    resetTransientState();
    setSelectedCourseId(nextCourseId);
  };

  const handleModuleInputChange = (e) => {
    const { name, value } = e.target;
    setModuleForm((prev) => ({
      ...prev,
      [name]: value,
    }));
  };

  const handleCreateModule = async (e) => {
    e.preventDefault();

    if (!selectedCourseId) {
      setError("Please select a course first.");
      return;
    }

    if (!currentUserId) {
      setError("Could not determine the logged-in user.");
      return;
    }

    const courseIdForRequest = String(selectedCourseIdRef.current);

    try {
      setError("");
      setSuccessMessage("");

      await createModule(courseIdForRequest, {
        title: moduleForm.title,
        description: moduleForm.description,
        createdBy: currentUserId,
      });

      if (selectedCourseIdRef.current !== courseIdForRequest) {
        return;
      }

      setSuccessMessage("Module created successfully.");
      setModuleForm({ title: "", description: "" });
      await loadContent(courseIdForRequest);
    } catch (err) {
      if (selectedCourseIdRef.current === courseIdForRequest) {
        setError(err.message || "Failed to create module.");
      }
    }
  };

  const handleLessonInputChange = (moduleId, field, value) => {
    setLessonForms((prev) => ({
      ...prev,
      [moduleId]: {
        ...prev[moduleId],
        [field]: value,
      },
    }));
  };

  const handleCreateLesson = async (e, moduleId) => {
    e.preventDefault();

    if (!currentUserId) {
      setError("Could not determine the logged-in user.");
      return;
    }

    const courseIdForRequest = String(selectedCourseIdRef.current);
    const form = lessonForms[moduleId] || {
      title: "",
      description: "",
      required: true,
    };

    try {
      setError("");
      setSuccessMessage("");

      await addLesson(moduleId, {
        title: form.title,
        description: form.description,
        required: form.required ?? true,
        createdBy: currentUserId,
      });

      if (selectedCourseIdRef.current !== courseIdForRequest) {
        return;
      }

      setSuccessMessage("Lesson created successfully.");

      setLessonForms((prev) => ({
        ...prev,
        [moduleId]: {
          title: "",
          description: "",
          required: true,
        },
      }));

      await loadContent(courseIdForRequest);
    } catch (err) {
      if (selectedCourseIdRef.current === courseIdForRequest) {
        setError(err.message || "Failed to create lesson.");
      }
    }
  };

  const handleResourceInputChange = (lessonId, field, value) => {
    setResourceForms((prev) => ({
      ...prev,
      [lessonId]: {
        ...prev[lessonId],
        [field]: value,
      },
    }));
  };

  const handleCreateResource = async (e, lessonId) => {
    e.preventDefault();

    if (!currentUserId) {
      setError("Could not determine the logged-in user.");
      return;
    }

    const courseIdForRequest = String(selectedCourseIdRef.current);
    const form = resourceForms[lessonId] || {
      title: "",
      description: "",
      resourceType: "LINK",
      resourceUrl: "",
      fileName: "",
      mimeType: "",
    };

    try {
      setError("");
      setSuccessMessage("");

      await addResource(lessonId, {
        title: form.title,
        description: form.description,
        resourceType: form.resourceType,
        resourceUrl: form.resourceUrl,
        fileName: form.fileName || null,
        mimeType: form.mimeType || null,
        createdBy: currentUserId,
      });

      if (selectedCourseIdRef.current !== courseIdForRequest) {
        return;
      }

      setSuccessMessage("Resource created successfully.");

      setResourceForms((prev) => ({
        ...prev,
        [lessonId]: {
          title: "",
          description: "",
          resourceType: "LINK",
          resourceUrl: "",
          fileName: "",
          mimeType: "",
        },
      }));

      await loadContent(courseIdForRequest);
    } catch (err) {
      if (selectedCourseIdRef.current === courseIdForRequest) {
        setError(err.message || "Failed to create resource.");
      }
    }
  };

  const startEditModule = (module) => {
    setEditingModuleId(module.id);
    setEditingModuleForm({
      title: module.title,
      description: module.description || "",
    });
  };

  const cancelEditModule = () => {
    setEditingModuleId(null);
    setEditingModuleForm({
      title: "",
      description: "",
    });
  };

  const handleEditModuleChange = (field, value) => {
    setEditingModuleForm((prev) => ({
      ...prev,
      [field]: value,
    }));
  };

  const handleUpdateModule = async (moduleId) => {
    const courseIdForRequest = String(selectedCourseIdRef.current);

    try {
      setError("");
      setSuccessMessage("");

      await updateModule(moduleId, {
        title: editingModuleForm.title,
        description: editingModuleForm.description,
      });

      if (selectedCourseIdRef.current !== courseIdForRequest) {
        return;
      }

      setSuccessMessage("Module updated successfully.");
      cancelEditModule();
      await loadContent(courseIdForRequest);
    } catch (err) {
      if (selectedCourseIdRef.current === courseIdForRequest) {
        setError(err.message || "Failed to update module.");
      }
    }
  };

  const handleDeleteModule = async (moduleId) => {
    const confirmed = window.confirm(
      "Are you sure you want to delete this module and all its lessons/resources?"
    );

    if (!confirmed) {
      return;
    }

    const courseIdForRequest = String(selectedCourseIdRef.current);

    try {
      setError("");
      setSuccessMessage("");

      await deleteModule(moduleId);

      if (selectedCourseIdRef.current !== courseIdForRequest) {
        return;
      }

      setSuccessMessage("Module deleted successfully.");
      await loadContent(courseIdForRequest);
    } catch (err) {
      if (selectedCourseIdRef.current === courseIdForRequest) {
        setError(err.message || "Failed to delete module.");
      }
    }
  };

  const startEditLesson = (lesson) => {
    setEditingLessonId(lesson.id);
    setEditingLessonForm({
      title: lesson.title,
      description: lesson.description || "",
      required: lesson.required,
    });
  };

  const cancelEditLesson = () => {
    setEditingLessonId(null);
    setEditingLessonForm({
      title: "",
      description: "",
      required: true,
    });
  };

  const handleEditLessonChange = (field, value) => {
    setEditingLessonForm((prev) => ({
      ...prev,
      [field]: value,
    }));
  };

  const handleUpdateLesson = async (lessonId) => {
    const courseIdForRequest = String(selectedCourseIdRef.current);

    try {
      setError("");
      setSuccessMessage("");

      await updateLesson(lessonId, {
        title: editingLessonForm.title,
        description: editingLessonForm.description,
        required: editingLessonForm.required,
      });

      if (selectedCourseIdRef.current !== courseIdForRequest) {
        return;
      }

      setSuccessMessage("Lesson updated successfully.");
      cancelEditLesson();
      await loadContent(courseIdForRequest);
    } catch (err) {
      if (selectedCourseIdRef.current === courseIdForRequest) {
        setError(err.message || "Failed to update lesson.");
      }
    }
  };

  const handleDeleteLesson = async (lessonId) => {
    const confirmed = window.confirm(
      "Are you sure you want to delete this lesson and all its resources?"
    );

    if (!confirmed) {
      return;
    }

    const courseIdForRequest = String(selectedCourseIdRef.current);

    try {
      setError("");
      setSuccessMessage("");

      await deleteLesson(lessonId);

      if (selectedCourseIdRef.current !== courseIdForRequest) {
        return;
      }

      setSuccessMessage("Lesson deleted successfully.");
      await loadContent(courseIdForRequest);
    } catch (err) {
      if (selectedCourseIdRef.current === courseIdForRequest) {
        setError(err.message || "Failed to delete lesson.");
      }
    }
  };

  const selectedCourse = ownedCourses.find(
    (course) => String(course.id) === String(selectedCourseId)
  );

  if (coursesLoading) {
    return (
      <div style={styles.container}>
        <h1 style={styles.heading}>Trainer workspace</h1>
        <p style={styles.message}>Loading your courses...</p>
      </div>
    );
  }

  return (
    <div style={styles.container}>
      <h1 style={styles.heading}>Trainer workspace</h1>

      {error && <div style={styles.error}>{error}</div>}
      {successMessage && <div style={styles.success}>{successMessage}</div>}

      <section style={styles.section}>
        <h2 style={styles.sectionTitle}>Select Course</h2>

        {ownedCourses.length === 0 ? (
          <p style={styles.message}>You do not currently manage any courses.</p>
        ) : (
          <>
            <select
              value={selectedCourseId}
              onChange={handleCourseChange}
              style={styles.input}
            >
              {ownedCourses.map((course) => (
                <option key={course.id} value={course.id}>
                  {course.title}
                </option>
              ))}
            </select>

            {selectedCourse && (
              <p style={{ ...styles.message, marginTop: "0.75rem" }}>
                Managing content for: <strong>{selectedCourse.title}</strong>
              </p>
            )}
          </>
        )}
      </section>

      {!selectedCourseId ? null : (
        <>
          <section style={styles.section}>
            <h2 style={styles.sectionTitle}>Create Module</h2>
            <form onSubmit={handleCreateModule} style={styles.form}>
              <input
                type="text"
                name="title"
                placeholder="Module title"
                value={moduleForm.title}
                onChange={handleModuleInputChange}
                style={styles.input}
                required
              />
              <textarea
                name="description"
                placeholder="Module description"
                value={moduleForm.description}
                onChange={handleModuleInputChange}
                style={styles.textarea}
              />
              <button type="submit" style={styles.button}>
                Create Module
              </button>
            </form>
          </section>

          <section style={styles.section}>
            <h2 style={styles.sectionTitle}>Course Outline</h2>

            {loading ? (
              <p style={styles.message}>Loading course content...</p>
            ) : modules.length === 0 ? (
              <p style={styles.message}>No modules available yet.</p>
            ) : (
              modules.map((module) => {
                const lessonForm = lessonForms[module.id] || {
                  title: "",
                  description: "",
                  required: true,
                };

                return (
                  <div key={module.id} style={styles.moduleCard}>
                    {editingModuleId === module.id ? (
                      <div style={styles.editBox}>
                        <input
                          type="text"
                          value={editingModuleForm.title}
                          onChange={(e) =>
                            handleEditModuleChange("title", e.target.value)
                          }
                          style={styles.input}
                        />
                        <textarea
                          value={editingModuleForm.description}
                          onChange={(e) =>
                            handleEditModuleChange("description", e.target.value)
                          }
                          style={styles.textarea}
                        />
                        <div style={styles.actionRow}>
                          <button
                            type="button"
                            style={styles.button}
                            onClick={() => handleUpdateModule(module.id)}
                          >
                            Save Module
                          </button>
                          <button
                            type="button"
                            style={styles.secondaryButton}
                            onClick={cancelEditModule}
                          >
                            Cancel
                          </button>
                        </div>
                      </div>
                    ) : (
                      <>
                        <h3 style={styles.moduleTitle}>
                          {module.position}. {module.title}
                        </h3>
                        <p style={styles.moduleDescription}>{module.description}</p>

                        <div style={styles.actionRow}>
                          <button
                            type="button"
                            style={styles.button}
                            onClick={() => startEditModule(module)}
                          >
                            Edit Module
                          </button>
                          <button
                            type="button"
                            style={styles.dangerButton}
                            onClick={() => handleDeleteModule(module.id)}
                          >
                            Delete Module
                          </button>
                        </div>
                      </>
                    )}

                    <div style={styles.lessonList}>
                      {module.lessons && module.lessons.length > 0 ? (
                        module.lessons.map((lesson) => {
                          const resourceForm = resourceForms[lesson.id] || {
                            title: "",
                            description: "",
                            resourceType: "LINK",
                            resourceUrl: "",
                            fileName: "",
                            mimeType: "",
                          };

                          return (
                            <div key={lesson.id} style={styles.lessonCard}>
                              {editingLessonId === lesson.id ? (
                                <div style={styles.editBox}>
                                  <input
                                    type="text"
                                    value={editingLessonForm.title}
                                    onChange={(e) =>
                                      handleEditLessonChange("title", e.target.value)
                                    }
                                    style={styles.input}
                                  />
                                  <textarea
                                    value={editingLessonForm.description}
                                    onChange={(e) =>
                                      handleEditLessonChange(
                                        "description",
                                        e.target.value
                                      )
                                    }
                                    style={styles.textarea}
                                  />
                                  <label style={styles.checkboxLabel}>
                                    <input
                                      type="checkbox"
                                      checked={editingLessonForm.required}
                                      onChange={(e) =>
                                        handleEditLessonChange(
                                          "required",
                                          e.target.checked
                                        )
                                      }
                                    />
                                    Required lesson
                                  </label>
                                  <div style={styles.actionRow}>
                                    <button
                                      type="button"
                                      style={styles.button}
                                      onClick={() => handleUpdateLesson(lesson.id)}
                                    >
                                      Save Lesson
                                    </button>
                                    <button
                                      type="button"
                                      style={styles.secondaryButton}
                                      onClick={cancelEditLesson}
                                    >
                                      Cancel
                                    </button>
                                  </div>
                                </div>
                              ) : (
                                <>
                                  <strong>
                                    {lesson.position}. {lesson.title}
                                  </strong>
                                  <p style={styles.lessonDescription}>
                                    {lesson.description}
                                  </p>
                                  <p style={styles.lessonMeta}>
                                    {lesson.required ? "Required" : "Optional"}
                                  </p>

                                  <div style={styles.actionRow}>
                                    <button
                                      type="button"
                                      style={styles.button}
                                      onClick={() => startEditLesson(lesson)}
                                    >
                                      Edit Lesson
                                    </button>
                                    <button
                                      type="button"
                                      style={styles.dangerButton}
                                      onClick={() => handleDeleteLesson(lesson.id)}
                                    >
                                      Delete Lesson
                                    </button>
                                  </div>
                                </>
                              )}

                              <div style={styles.resourceSection}>
                                <h4 style={styles.resourceHeading}>Resources</h4>

                                {lesson.resources && lesson.resources.length > 0 ? (
                                  lesson.resources.map((resource) => (
                                    <div key={resource.id} style={styles.resourceCard}>
                                      <strong>{resource.title}</strong>
                                      <p style={styles.resourceDescription}>
                                        {resource.description}
                                      </p>
                                      <p style={styles.resourceMeta}>
                                        {resource.resourceType}
                                      </p>
                                      <a
                                        href={resource.resourceUrl}
                                        target="_blank"
                                        rel="noreferrer"
                                        style={styles.resourceLink}
                                      >
                                        Open Resource
                                      </a>
                                    </div>
                                  ))
                                ) : (
                                  <p style={styles.message}>No resources yet.</p>
                                )}

                                <form
                                  onSubmit={(e) => handleCreateResource(e, lesson.id)}
                                  style={styles.form}
                                >
                                  <h5 style={styles.subheading}>Add Resource</h5>

                                  <input
                                    type="text"
                                    placeholder="Resource title"
                                    value={resourceForm.title}
                                    onChange={(e) =>
                                      handleResourceInputChange(
                                        lesson.id,
                                        "title",
                                        e.target.value
                                      )
                                    }
                                    style={styles.input}
                                    required
                                  />

                                  <textarea
                                    placeholder="Resource description"
                                    value={resourceForm.description}
                                    onChange={(e) =>
                                      handleResourceInputChange(
                                        lesson.id,
                                        "description",
                                        e.target.value
                                      )
                                    }
                                    style={styles.textarea}
                                  />

                                  <select
                                    value={resourceForm.resourceType}
                                    onChange={(e) =>
                                      handleResourceInputChange(
                                        lesson.id,
                                        "resourceType",
                                        e.target.value
                                      )
                                    }
                                    style={styles.input}
                                  >
                                    <option value="LINK">LINK</option>
                                    <option value="VIDEO">VIDEO</option>
                                    <option value="DOCUMENT">DOCUMENT</option>
                                    <option value="IMAGE">IMAGE</option>
                                    <option value="OTHER">OTHER</option>
                                  </select>

                                  <input
                                    type="text"
                                    placeholder="Resource URL"
                                    value={resourceForm.resourceUrl}
                                    onChange={(e) =>
                                      handleResourceInputChange(
                                        lesson.id,
                                        "resourceUrl",
                                        e.target.value
                                      )
                                    }
                                    style={styles.input}
                                    required
                                  />

                                  <input
                                    type="text"
                                    placeholder="File name (optional)"
                                    value={resourceForm.fileName}
                                    onChange={(e) =>
                                      handleResourceInputChange(
                                        lesson.id,
                                        "fileName",
                                        e.target.value
                                      )
                                    }
                                    style={styles.input}
                                  />

                                  <input
                                    type="text"
                                    placeholder="MIME type (optional)"
                                    value={resourceForm.mimeType}
                                    onChange={(e) =>
                                      handleResourceInputChange(
                                        lesson.id,
                                        "mimeType",
                                        e.target.value
                                      )
                                    }
                                    style={styles.input}
                                  />

                                  <button type="submit" style={styles.button}>
                                    Add Resource
                                  </button>
                                </form>
                              </div>
                            </div>
                          );
                        })
                      ) : (
                        <p style={styles.message}>No lessons yet.</p>
                      )}
                    </div>

                    <form
                      onSubmit={(e) => handleCreateLesson(e, module.id)}
                      style={styles.form}
                    >
                      <h4 style={styles.subheading}>Add Lesson</h4>
                      <input
                        type="text"
                        placeholder="Lesson title"
                        value={lessonForm.title}
                        onChange={(e) =>
                          handleLessonInputChange(module.id, "title", e.target.value)
                        }
                        style={styles.input}
                        required
                      />
                      <textarea
                        placeholder="Lesson description"
                        value={lessonForm.description}
                        onChange={(e) =>
                          handleLessonInputChange(
                            module.id,
                            "description",
                            e.target.value
                          )
                        }
                        style={styles.textarea}
                      />
                      <label style={styles.checkboxLabel}>
                        <input
                          type="checkbox"
                          checked={lessonForm.required ?? true}
                          onChange={(e) =>
                            handleLessonInputChange(
                              module.id,
                              "required",
                              e.target.checked
                            )
                          }
                        />
                        Required lesson
                      </label>
                      <button type="submit" style={styles.button}>
                        Add Lesson
                      </button>
                    </form>
                  </div>
                );
              })
            )}
          </section>
        </>
      )}
    </div>
  );
}

const styles = {
  container: {
    maxWidth: "1000px",
    margin: "0 auto",
    padding: "2rem",
    fontFamily: "inherit",
    background: "#f5f2e8",
    minHeight: "100vh",
  },
  heading: {
    marginBottom: "1.5rem",
    color: "#173b3a",
    fontSize: "2rem",
    borderBottom: "3px solid #236b63",
    display: "inline-block",
    paddingBottom: "0.4rem",
  },
  section: {
    backgroundColor: "#fdfcf7",
    padding: "1.25rem",
    borderRadius: "14px",
    border: "1px solid #d9d6c8",
    boxShadow: "0 4px 12px rgba(23, 59, 58, 0.06)",
    marginBottom: "1.5rem",
  },
  sectionTitle: {
    marginBottom: "1rem",
    color: "#173b3a",
  },
  subheading: {
    marginBottom: "0.75rem",
    color: "#173b3a",
  },
  form: {
    display: "flex",
    flexDirection: "column",
    gap: "0.75rem",
    marginTop: "1rem",
  },
  input: {
    padding: "0.75rem",
    borderRadius: "8px",
    border: "1px solid #d9d6c8",
    fontSize: "1rem",
  },
  textarea: {
    padding: "0.75rem",
    borderRadius: "8px",
    border: "1px solid #d9d6c8",
    fontSize: "1rem",
    minHeight: "90px",
    resize: "vertical",
  },
  button: {
    width: "fit-content",
    padding: "0.65rem 1rem",
    border: "none",
    borderRadius: "8px",
    background: "#236b63",
    color: "#fdfcf7",
    cursor: "pointer",
    fontWeight: "bold",
    boxShadow: "0 4px 10px rgba(23, 59, 58, 0.15)",
  },
  secondaryButton: {
    width: "fit-content",
    padding: "0.65rem 1rem",
    border: "1px solid #a9b3ae",
    borderRadius: "8px",
    backgroundColor: "#fdfcf7",
    color: "#173b3a",
    cursor: "pointer",
    fontWeight: "bold",
  },
  dangerButton: {
    width: "fit-content",
    padding: "0.65rem 1rem",
    border: "none",
    borderRadius: "8px",
    backgroundColor: "#a34532",
    color: "#fdfcf7",
    cursor: "pointer",
    fontWeight: "bold",
  },
  actionRow: {
    display: "flex",
    gap: "0.75rem",
    flexWrap: "wrap",
    marginTop: "0.75rem",
  },
  editBox: {
    backgroundColor: "#fdfcf7",
    border: "1px solid #d9d6c8",
    borderRadius: "10px",
    padding: "1rem",
  },
  moduleCard: {
    backgroundColor: "#fdfcf7",
    border: "1px solid #d9d6c8",
    borderRadius: "12px",
    padding: "1rem",
    marginBottom: "1rem",
  },
  moduleTitle: {
    color: "#173b3a",
    marginBottom: "0.4rem",
  },
  moduleDescription: {
    color: "#5c6b69",
    marginBottom: "1rem",
    whiteSpace: "pre-wrap",
  },
  lessonList: {
    marginBottom: "1rem",
  },
  lessonCard: {
    backgroundColor: "#fdfcf7",
    border: "1px solid #d9d6c8",
    borderRadius: "10px",
    padding: "0.75rem",
    marginBottom: "0.75rem",
  },
  lessonDescription: {
    color: "#5c6b69",
    margin: "0.4rem 0",
    whiteSpace: "pre-wrap",
  },
  lessonMeta: {
    color: "#236b63",
    fontWeight: "bold",
    fontSize: "0.9rem",
  },
  checkboxLabel: {
    display: "flex",
    alignItems: "center",
    gap: "0.5rem",
    color: "#173b3a",
  },
  resourceSection: {
    marginTop: "1rem",
    padding: "1rem",
    backgroundColor: "#f5f2e8",
    borderRadius: "10px",
    border: "1px solid #d9d6c8",
  },
  resourceHeading: {
    color: "#173b3a",
    marginBottom: "0.75rem",
  },
  resourceCard: {
    backgroundColor: "#fdfcf7",
    border: "1px solid #d9d6c8",
    borderRadius: "8px",
    padding: "0.75rem",
    marginBottom: "0.75rem",
  },
  resourceDescription: {
    color: "#5c6b69",
    margin: "0.35rem 0",
    whiteSpace: "pre-wrap",
  },
  resourceMeta: {
    color: "#236b63",
    fontWeight: "bold",
    fontSize: "0.9rem",
  },
  resourceLink: {
    color: "#236b63",
    fontWeight: "bold",
    textDecoration: "none",
  },
  message: {
    color: "#173b3a",
  },
  error: {
    color: "#a34532",
    backgroundColor: "#f6e5df",
    padding: "1rem",
    borderRadius: "8px",
    border: "1px solid #e2b3a7",
    marginBottom: "1rem",
  },
  success: {
    color: "#236b63",
    backgroundColor: "#eef3d6",
    padding: "1rem",
    borderRadius: "8px",
    border: "1px solid #c9d6b0",
    marginBottom: "1rem",
  },
};

export default TrainerContentManagerPage;
