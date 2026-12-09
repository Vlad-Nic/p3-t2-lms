const FEEDBACK_ROLES = new Map([
    ["success", "status"],
    ["error", "alert"],
    ["warning", "alert"],
    ["info", "status"],
]);

export default function FeedbackMessage({
    message,
    type = "info",
    onDismiss,
    className = "",
}) {
    if (typeof message !== "string" || message.trim() === "") {
        return null;
    }

    const variant = FEEDBACK_ROLES.has(type)
        ? type
        : "info";

    const classes = [
        "m4-feedback-message",
        `m4-feedback-message--${variant}`,
        className,
    ].filter(Boolean).join(" ");

    return (
        <div
            className={classes}
            role={FEEDBACK_ROLES.get(variant)}
        >
            <span className="m4-feedback-message-text">
                {message}
            </span>

            {typeof onDismiss === "function" && (
                <button
                    type="button"
                    className="m4-feedback-dismiss"
                    aria-label="Dismiss message"
                    onClick={onDismiss}
                >
                    <span aria-hidden="true">×</span>
                </button>
            )}
        </div>
    );
}