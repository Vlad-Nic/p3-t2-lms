function describe({ document, page, section }) {
    return [document, page && `page ${page}`, section].filter(Boolean).join(", ");
}

export default function SourceList({ sources }) {
    const labels = [...new Set(sources.map(describe))];
    if (labels.length === 0) return null;

    return (
        <div className="m5-chat-sources">
            <strong>Sources</strong>
            <ul aria-label="Sources">
                {labels.map((label) => (
                    <li key={label}>{label}</li>
                ))}
            </ul>
        </div>
    );
}
