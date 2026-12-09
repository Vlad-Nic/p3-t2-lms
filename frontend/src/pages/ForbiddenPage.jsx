import { Link } from "react-router-dom";

// 403: logged in, but this role may not open the page.
export default function ForbiddenPage() {
    return (
        <main className="lms-message-page">
            <h1>403 - Access denied</h1>
            <p>You do not have permission to view this page.</p>
            <Link to="/">Go to your home page</Link>
        </main>
    );
}
