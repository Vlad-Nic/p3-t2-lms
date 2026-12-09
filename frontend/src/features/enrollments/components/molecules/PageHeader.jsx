export default function PageHeader({
    title,
    description,
    actions,
    className = "",
}) {
    const classes = [
        "m4-page-header",
        "m4-page-header--structured",
        className,
    ].filter(Boolean).join(" ");

    return (
        <header className={classes}>
            <div className="m4-page-header-content">
                <h1 className="m4-page-title">
                    {title}
                </h1>

                {description && (
                    <p className="m4-page-description">
                        {description}
                    </p>
                )}
            </div>

            {actions && (
                <div className="m4-page-header-actions">
                    {actions}
                </div>
            )}
        </header>
    );
}