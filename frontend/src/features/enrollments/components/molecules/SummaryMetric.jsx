import Card from "../atoms/Card.jsx";

function formatMetricValue(value) {
    if (typeof value === "number") {
        return Number.isFinite(value)
            ? value
            : "—";
    }

    if (typeof value === "string" && value.trim() !== "") {
        return value;
    }

    return "—";
}

export default function SummaryMetric({
    label,
    value,
    description,
    className = "",
}) {
    const classes = [
        "m4-summary-metric",
        className,
    ].filter(Boolean).join(" ");

    return (
        <Card className={classes}>
            <span className="m4-summary-metric-label">
                {label}
            </span>

            <span className="m4-summary-metric-value">
                {formatMetricValue(value)}
            </span>

            {description && (
                <p className="m4-summary-metric-description">
                    {description}
                </p>
            )}
        </Card>
    );
}