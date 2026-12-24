const STATUS_CONFIG = new Map([
    ["CONFIRMED", { label: "Confirmed", variant: "success" }],
    ["PENDING", { label: "Pending", variant: "neutral" }],
    ["REJECTED", { label: "Rejected", variant: "danger" }],
    ["ACTIVE", {
        label: "Enrolled",
        variant: "success",
    }],
    ["CANCELLED", {
        label: "Cancelled",
        variant: "neutral",
    }],
    ["COMPLETED", {
        label: "Completed",
        variant: "success",
    }],
    ["DRAFT", {
        label: "Draft",
        variant: "neutral",
    }],
    ["PUBLISHED", {
        label: "Published",
        variant: "primary",
    }],
    ["CLOSED", {
        label: "Closed",
        variant: "neutral",
    }],
    ["PASSED", {
        label: "Passed",
        variant: "success",
    }],
    ["FAILED", {
        label: "Not passed",
        variant: "danger",
    }],
]);

const UNKNOWN_STATUS = {
    label: "Unknown",
    variant: "neutral",
};

export default function StatusBadge({
    status,
    className = "",
}) {
    const { label, variant } =
        STATUS_CONFIG.get(status) ?? UNKNOWN_STATUS;

    const classes = [
        "m4-status-badge",
        `m4-status-badge--${variant}`,
        className,
    ].filter(Boolean).join(" ");

    return (
        <span className={classes}>
            {label}
        </span>
    );
}