// Stand-in for a page a module hasn't built yet. Replace it in src/routes/AppRoutes.jsx.
export default function PlaceholderPage({ title, owner }) {
    return (
        <section>
            <h1>{title}</h1>
            <p>Coming soon{owner ? ` (${owner})` : ""}.</p>
        </section>
    );
}
