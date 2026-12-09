export default function LoadingState({
    message = "Loading...",
    className = "",
}) {
    const displayMessage =
        typeof message === "string" && message.trim() !== ""
            ? message
            : "Loading...";

    const classes = [
        "m4-loading-state",
        className,
    ].filter(Boolean).join(" ");

    return (
        <div
            className={classes}
            role="status"
            aria-busy="true"
        >
            <span
                className="m4-loading-spinner"
                aria-hidden="true"
            />

            <span className="m4-loading-message">
                {displayMessage}
            </span>
        </div>
    );
}