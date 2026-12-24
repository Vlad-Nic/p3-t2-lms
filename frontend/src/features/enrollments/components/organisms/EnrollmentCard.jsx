import Button from "../../../../components/atoms/Button.jsx";
import Card from "../atoms/Card.jsx";
import StatusBadge from "../atoms/StatusBadge.jsx";

function formatEnrollmentDate(enrolledAt) {
    if (
        typeof enrolledAt !== "string" ||
        enrolledAt.trim() === ""
    ) {
        return null;
    }

    const date = new Date(enrolledAt);

    if (Number.isNaN(date.getTime())) {
        return null;
    }

    return date.toLocaleDateString();
}

export default function EnrollmentCard({
    course,
    enrollment,
    busy,
    onEnroll,
    onCancel,
    onContinueLearning,
    onViewAssessments,
    onLeaveReview,
}) {
    const status = enrollment?.status;

    const isEnrolled =
        status === "ACTIVE" || status === "CONFIRMED" ||
        status === "COMPLETED";

    const canEnroll =
        !enrollment ||
        status === "CANCELLED" || status === "REJECTED";

    const enrollmentDate = formatEnrollmentDate(
        enrollment?.enrolledAt
    );

    return (
        <Card
            as="article"
            className="m4-enrollment-card"
        >
            <div
                className="m4-course-banner"
                aria-hidden="true"
            >
                <span className="m4-course-decoration" />
            </div>

            <div className="m4-card-content">
                <div className="m4-card-meta">
                    <span className="m4-category">
                        {course.category}
                    </span>

                    {enrollment && (
                        <StatusBadge
                            status={
                                isEnrolled || ["CANCELLED", "PENDING", "REJECTED"].includes(status)
                                    ? status
                                    : "UNKNOWN"
                            }
                        />
                    )}
                </div>

                <h2>{course.title}</h2>

                <p>{course.description}</p>

                {status === "PENDING" && <p>Waiting for course validation.</p>}
                {status === "REJECTED" && <p>{enrollment.rejectionReason || "Enrollment was rejected."}</p>}
                {enrollmentDate && (
                    <p className="m4-enrollment-date">
                        Enrolled on {enrollmentDate}
                    </p>
                )}

                <div className="m4-card-actions">
                    {isEnrolled && (
                        <>
                            {onContinueLearning && (
                                <Button
                                    className="m4-button-primary"
                                    disabled={busy}
                                    onClick={() => onContinueLearning(course.id)}
                                >
                                    Continue learning
                                </Button>
                            )}
                            <Button
                                className={onContinueLearning ? "m4-button-secondary" : "m4-button-primary"}
                                disabled={busy}
                                onClick={() =>
                                    onViewAssessments(course.id)
                                }
                            >
                                View assessments
                            </Button>

                            {status === "COMPLETED" && onLeaveReview && (
                                <Button
                                    className="m4-button-secondary"
                                    disabled={busy}
                                    onClick={() =>
                                        onLeaveReview(course.id)
                                    }
                                >
                                    Leave a review
                                </Button>
                            )}

                            {onCancel && <Button
                                className="m4-button-secondary"
                                disabled={busy}
                                onClick={() =>
                                    onCancel(enrollment.id)
                                }
                            >
                                Unenroll
                            </Button>}
                        </>
                    )}

                    {canEnroll && (
                        <Button
                            className="m4-button-primary"
                            disabled={busy}
                            onClick={() =>
                                onEnroll(course.id)
                            }
                        >
                            {busy
                                ? "Please wait..."
                                : enrollment
                                    ? "Enroll again"
                                    : "Enroll now"}
                        </Button>
                    )}
                </div>
            </div>
        </Card>
    );
}