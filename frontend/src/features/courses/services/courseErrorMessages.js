// Step 20: turns a CourseApiError from a management call into a short, safe
// sentence for the page. The server's own message is never shown (courseApi
// replaces it), so each known error code gets a plain explanation here.
const MESSAGES = new Map([
    ["COURSE_NOT_READY", "This course can't be published yet. It needs a category and a trainer."],
    ["INVALID_STATUS", "That change isn't allowed for the course's current status."],
    ["COURSE_PUBLISHED", "Archive this course before deleting it."],
    ["LAST_OBJECTIVE", "A published course must keep at least one objective."],
    ["PREREQUISITE_CYCLE", "That prerequisite would create a loop between courses."],
    ["PREREQUISITE_EXISTS", "That course is already a prerequisite."],
    ["INVALID_COURSE", "That course can't be used as a prerequisite."],
    ["NOT_A_TRAINER", "That user is not an active trainer."],
    ["NOT_COURSE_OWNER", "You can only change your own courses."],
    ["CONCURRENT_UPDATE", "Someone else changed this course. Reload the page and try again."],
    ["CATEGORY_EXISTS", "A category with that name already exists."],
    ["CATEGORY_IN_USE", "This category is still used by a course, so it can't be deleted."],
]);

// Fallbacks by HTTP status when the code is not one of the above.
const STATUS_MESSAGES = new Map([
    [0, "Unable to reach the server. Check your connection and try again."],
    [400, "Please check the highlighted values and try again."],
    [403, "You do not have permission to make this change."],
    [404, "That item no longer exists. Refresh the page."],
]);

export function managementErrorMessage(error) {
    return MESSAGES.get(error?.code) ??
        STATUS_MESSAGES.get(error?.status) ??
        "Something went wrong. Please try again.";
}
