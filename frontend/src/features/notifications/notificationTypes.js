export const NOTIFICATION_TYPES = Object.freeze([
    { type: "ENROLLMENT_CONFIRMED", label: "Enrollment confirmed", description: "A course accepted your enrollment." },
    { type: "ENROLLMENT_REJECTED", label: "Enrollment rejected", description: "A course could not accept your enrollment." },
    { type: "ASSESSMENT_GRADED", label: "Assessment graded", description: "A result is ready for an assessment you took." },
    { type: "COURSE_ARCHIVED", label: "Course archived", description: "A course you are enrolled in was archived." },
    { type: "REVIEW_POSTED", label: "New review on my course", description: "A learner reviewed a course you teach." },
]);

export function notificationTypeLabel(type) {
    return NOTIFICATION_TYPES.find((entry) => entry.type === type)?.label ?? type;
}
