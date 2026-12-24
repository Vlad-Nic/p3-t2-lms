import React, { useEffect, useState } from "react";
import { useParams } from "react-router-dom";
import { useAuth } from "../features/identity/auth/AuthContext.jsx";
import {
  getCourseContent,
  getCourseProgress,
  markLessonComplete,
} from "../services/contentService";

function CourseContentPage() {
  const { courseId } = useParams();
  const { user } = useAuth();
  const learnerId = user?.id;

  const [modules, setModules] = useState([]);
  const [progressData, setProgressData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [actionLoading, setActionLoading] = useState(false);
  const [error, setError] = useState("");

  const loadData = async () => {
    if (!courseId) {
      setError("Missing course ID.");
      setLoading(false);
      return;
    }

    if (!learnerId) {
      setError("Could not determine the logged-in user.");
      setLoading(false);
      return;
    }

    try {
      setLoading(true);
      setError("");

      const [content, progress] = await Promise.all([
        getCourseContent(courseId),
        getCourseProgress(learnerId, courseId),
      ]);

      setModules(Array.isArray(content) ? content : []);
      setProgressData(progress || null);
    } catch (err) {
      setError(err.message || "Something went wrong while loading data.");
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [courseId, learnerId]);

  const handleMarkComplete = async (lessonId) => {
    if (!learnerId) {
      setError("Could not determine the logged-in user.");
      return;
    }

    try {
      setActionLoading(true);
      setError("");

      await markLessonComplete(learnerId, lessonId);
      await loadData();
    } catch (err) {
      setError(err.message || "Failed to update lesson.");
    } finally {
      setActionLoading(false);
    }
  };

  const findLessonProgress = (lessonId) => {
    const lessonProgressList = progressData?.lessonProgress;
    if (!Array.isArray(lessonProgressList)) {
      return null;
    }

    return (
      lessonProgressList.find(
        (progress) => String(progress.lessonId) === String(lessonId)
      ) || null
    );
  };

  if (loading) {
    return <div style={styles.message}>Loading course content...</div>;
  }

  if (error) {
    return <div style={styles.error}>{error}</div>;
  }

  return (
    <div style={styles.container}>
      <h1 style={styles.heading}>Course Content</h1>

      {progressData && (
        <div style={styles.progressSummary}>
          <h2 style={styles.sectionTitle}>Course Progress</h2>
          <p>
            <strong>Completion:</strong> {progressData.completionPercent ?? 0}%
          </p>
          <p>
            <strong>Status:</strong>{" "}
            {progressData.completed ? "Completed" : "In Progress"}
          </p>
        </div>
      )}

      {modules.length === 0 ? (
        <p style={styles.message}>No modules available.</p>
      ) : (
        modules.map((module) => (
          <div key={module.id} style={styles.moduleCard}>
            <h2 style={styles.moduleTitle}>
              {module.position}. {module.title}
            </h2>
            <p style={styles.moduleDescription}>{module.description || ""}</p>

            {!Array.isArray(module.lessons) || module.lessons.length === 0 ? (
              <p style={styles.message}>No lessons in this module.</p>
            ) : (
              module.lessons.map((lesson) => {
                const lessonProgress = findLessonProgress(lesson.id);

                return (
                  <div key={lesson.id} style={styles.lessonCard}>
                    <div style={styles.lessonHeader}>
                      <div>
                        <h3 style={styles.lessonTitle}>
                          {lesson.position}. {lesson.title}
                        </h3>
                        <p style={styles.lessonDescription}>
                          {lesson.description || ""}
                        </p>
                        <p style={styles.lessonMeta}>
                          {lesson.required ? "Required" : "Optional"}
                        </p>
                      </div>

                      <div style={styles.lessonActions}>
                        <p style={styles.lessonStatus}>
                          Status: {lessonProgress?.status || "NOT_STARTED"}
                        </p>
                        <p style={styles.lessonStatus}>
                          Progress: {lessonProgress?.progressPercent ?? 0}%
                        </p>

                        <button
                          style={styles.button}
                          onClick={() => handleMarkComplete(lesson.id)}
                          disabled={
                            actionLoading ||
                            lessonProgress?.status === "COMPLETED"
                          }
                        >
                          {lessonProgress?.status === "COMPLETED"
                            ? "Completed"
                            : "Mark Complete"}
                        </button>
                      </div>
                    </div>

                    {Array.isArray(lesson.resources) &&
                      lesson.resources.length > 0 && (
                        <div style={styles.resourcesSection}>
                          <h4 style={styles.resourcesTitle}>Resources</h4>
                          <ul style={styles.resourceList}>
                            {lesson.resources.map((resource) => (
                              <li key={resource.id} style={styles.resourceItem}>
                                <strong>{resource.title}</strong>{" "}
                                ({resource.resourceType || "RESOURCE"}){" "}
                                {resource.resourceUrl && (
                                  <a
                                    href={resource.resourceUrl}
                                    target="_blank"
                                    rel="noreferrer"
                                  >
                                    Open Resource
                                  </a>
                                )}
                              </li>
                            ))}
                          </ul>
                        </div>
                      )}
                  </div>
                );
              })
            )}
          </div>
        ))
      )}
    </div>
  );
}

const styles = {
  container: {
    maxWidth: "950px",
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
  sectionTitle: {
    marginBottom: "0.5rem",
    color: "#173b3a",
  },
  progressSummary: {
    backgroundColor: "#eef3d6",
    padding: "1rem 1.25rem",
    borderRadius: "12px",
    marginBottom: "2rem",
    border: "1px solid #d9d6c8",
    boxShadow: "0 4px 12px rgba(23, 59, 58, 0.06)",
  },
  moduleCard: {
    border: "1px solid #d9d6c8",
    borderRadius: "14px",
    padding: "1.25rem",
    marginBottom: "1.5rem",
    backgroundColor: "#fdfcf7",
    boxShadow: "0 4px 12px rgba(23, 59, 58, 0.06)",
  },
  moduleTitle: {
    marginBottom: "0.5rem",
    color: "#173b3a",
    fontSize: "1.3rem",
  },
  moduleDescription: {
    color: "#5c6b69",
    marginBottom: "1rem",
    whiteSpace: "pre-wrap",
  },
  lessonCard: {
    borderTop: "1px solid #d9d6c8",
    paddingTop: "1rem",
    marginTop: "1rem",
  },
  lessonHeader: {
    display: "flex",
    justifyContent: "space-between",
    gap: "1rem",
    alignItems: "flex-start",
  },
  lessonTitle: {
    marginBottom: "0.25rem",
    color: "#173b3a",
    fontSize: "1.05rem",
  },
  lessonDescription: {
    marginBottom: "0.5rem",
    color: "#5c6b69",
    whiteSpace: "pre-wrap",
  },
  lessonMeta: {
    fontSize: "0.9rem",
    color: "#236b63",
    fontWeight: "bold",
  },
  lessonActions: {
    minWidth: "180px",
    textAlign: "right",
    backgroundColor: "#f5f2e8",
    padding: "0.75rem",
    borderRadius: "10px",
    border: "1px solid #d9d6c8",
  },
  lessonStatus: {
    marginBottom: "0.25rem",
    fontSize: "0.95rem",
    color: "#173b3a",
  },
  button: {
    marginTop: "0.5rem",
    padding: "0.6rem 0.9rem",
    border: "none",
    borderRadius: "8px",
    background: "#236b63",
    color: "#fdfcf7",
    cursor: "pointer",
    fontWeight: "bold",
    boxShadow: "0 4px 10px rgba(23, 59, 58, 0.15)",
  },
  resourcesSection: {
    marginTop: "1rem",
    backgroundColor: "#f5f2e8",
    padding: "0.85rem",
    borderRadius: "8px",
    border: "1px solid #d9d6c8",
  },
  resourcesTitle: {
    marginBottom: "0.5rem",
    color: "#173b3a",
  },
  resourceList: {
    paddingLeft: "1.2rem",
  },
  resourceItem: {
    marginBottom: "0.5rem",
    color: "#173b3a",
  },
  message: {
    padding: "2rem",
    textAlign: "center",
    color: "#173b3a",
  },
  error: {
    color: "#a34532",
    backgroundColor: "#f6e5df",
    padding: "1rem",
    borderRadius: "8px",
    textAlign: "center",
    border: "1px solid #e2b3a7",
  },
};

export default CourseContentPage;