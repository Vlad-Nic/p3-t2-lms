// Template: centred card layout for the login and register screens.
// Look: .auth-layout in src/styles/theme.css.
export default function AuthLayout({ title, children, footer }) {
    return (
        <main className="auth-layout">
            <h1>{title}</h1>
            {children}
            {footer && <div className="auth-layout__footer">{footer}</div>}
        </main>
    );
}
