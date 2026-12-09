import Button from "../../../../components/atoms/Button.jsx";
import Card from "../atoms/Card.jsx";
import StatusBadge from "../atoms/StatusBadge.jsx";

function formatDescription(description) {
    return typeof description === "string"
        && description.trim() !== ""
        ? description
        : "No description provided.";
}

function formatPassingPercentage(percentage) {
    const isValid = Number.isFinite(percentage)
        && percentage >= 0
        && percentage <= 100;

    return isValid ? `${percentage}%` : "—";
}

export default function AssessmentCard({
    assessment,
    onViewDetails,
    selected = false,
    busy = false,
    className = "",
}) {
    const cardClassName = [
        "m4-assessment-card",
        selected && "m4-assessment-card--selected",
        className,
    ].filter(Boolean).join(" ");

    return (
        <Card
            as="article"
            className={cardClassName}
        >
            <div className="m4-assessment-card-header">
                <h3>{assessment.title}</h3>

                <StatusBadge status={assessment.status} />
            </div>

            <p className="m4-assessment-card-description">
                {formatDescription(assessment.description)}
            </p>

            <div className="m4-assessment-card-footer">
                <div className="m4-assessment-card-metric">
                    <span className="m4-assessment-card-metric-label">
                        Passing score
                    </span>

                    <span className="m4-assessment-card-metric-value">
                        {formatPassingPercentage(
                            assessment.passingPercentage
                        )}
                    </span>
                </div>

                <Button
                    className="m4-button-primary"
                    disabled={busy}
                    aria-current={selected ? "true" : undefined}
                    onClick={() => onViewDetails(assessment.id)}
                >
                    View details
                </Button>
            </div>
        </Card>
    );
}