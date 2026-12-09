export default function Card({
    as: Component = "div",
    children,
    className = "",
    ...props
}) {
    const classes = [
        "m4-card",
        className,
    ].filter(Boolean).join(" ");

    return (
        <Component
            {...props}
            className={classes}
        >
            {children}
        </Component>
    );
}