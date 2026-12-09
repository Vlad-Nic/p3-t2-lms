function normalizeProgress(value, max) {
    if (!Number.isFinite(max) || max <= 0) {
        return {
            value: 0,
            max: 1,
            percentage: 0,
        };
    }

    const safeValue = Number.isFinite(value)
        ? Math.min(Math.max(value, 0), max)
        : 0;

    return {
        value: safeValue,
        max,
        percentage: (safeValue / max) * 100,
    };
}

export default function ProgressBar({
    value = 0,
    max = 100,
    label = "Progress",
    className = "",
}) {
    const progress = normalizeProgress(value, max);

    const classes = [
        "m4-progress",
        className,
    ].filter(Boolean).join(" ");

    return (
        <div className={classes}>
            <div className="m4-progress-header">
                <span className="m4-progress-label">
                    {label}
                </span>

                <span className="m4-progress-count">
                    {progress.value} of {progress.max}
                </span>
            </div>

            <div
                className="m4-progress-track"
                role="progressbar"
                aria-label={label}
                aria-valuemin={0}
                aria-valuemax={progress.max}
                aria-valuenow={progress.value}
            >
                <div
                    className="m4-progress-fill"
                    style={{
                        width: `${progress.percentage}%`,
                    }}
                />
            </div>
        </div>
    );
}