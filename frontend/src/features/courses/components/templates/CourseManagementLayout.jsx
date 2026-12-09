// Template: the shared frame for the trainer/admin course pages (Step 20).
// It only arranges what the page passes in: a title, optional action links or
// buttons, an optional error/success message, and the page body.
import "../../styles/courses.css";

export default function CourseManagementLayout({ title, actions, message, error, children }) {
    return (
        <section aria-label={title} className="m2-courses">
            <header style={{ display: "flex", gap: "1rem", alignItems: "center", flexWrap: "wrap" }}>
                <h1 style={{ marginRight: "auto" }}>{title}</h1>
                {actions}
            </header>
            {/* role="alert" is read out immediately; role="status" politely. */}
            {error && <p role="alert">{error}</p>}
            {message && <p role="status">{message}</p>}
            {children}
        </section>
    );
}
