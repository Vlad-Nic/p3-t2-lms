import { useState } from "react";
import AuthLayout from "../components/templates/AuthLayout.jsx";
import LoginForm from "../components/organisms/LoginForm.jsx";
import Button from "../../../components/atoms/Button.jsx";
import { saveSession } from "../services/session.js";
import { toUserMessage } from "../services/authErrors.js";

// Page: connects the form to the API, stores the session, reports success upward.
export default function LoginPage({ authApi, onLoggedIn, onGoToRegister, notice }) {
    const [submitting, setSubmitting] = useState(false);
    const [serverError, setServerError] = useState("");

    async function handleLogin(credentials) {
        setSubmitting(true);
        setServerError("");
        try {
            const result = await authApi.login(credentials);
            saveSession(result);
            onLoggedIn(result.user);
        } catch (error) {
            setServerError(toUserMessage(error));
        } finally {
            setSubmitting(false);
        }
    }

    return (
        <AuthLayout
            title="Log in to LMS"
            footer={
                onGoToRegister && (
                    <p>
                        New here? <Button onClick={onGoToRegister}>Create an account</Button>
                    </p>
                )
            }
        >
            {notice && <p role="status">{notice}</p>}
            <LoginForm onSubmit={handleLogin} submitting={submitting} serverError={serverError} />
        </AuthLayout>
    );
}
