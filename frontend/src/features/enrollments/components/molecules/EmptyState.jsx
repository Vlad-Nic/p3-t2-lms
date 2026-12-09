import Card from "../atoms/Card.jsx";

export default function EmptyState({
    title = "Nothing to display",
    description,
    actions,
    className = "",
}) {
    const displayTitle =
        typeof title === "string" && title.trim() !== ""
            ? title
            : "Nothing to display";

    const hasDescription =
        typeof description === "string" &&
        description.trim() !== "";

    const classes = [
        "m4-empty-state",
        className,
    ].filter(Boolean).join(" ");

    return (
        <Card className={classes}>
            <h2 className="m4-empty-state-title">
                {displayTitle}
            </h2>

            {hasDescription && (
                <p className="m4-empty-state-description">
                    {description}
                </p>
            )}

            {actions && (
                <div className="m4-empty-state-actions">
                    {actions}
                </div>
            )}
        </Card>
    );
}