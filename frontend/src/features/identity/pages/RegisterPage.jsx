import { useState } from "react";
import AuthLayout from "../components/templates/AuthLayout.jsx";
import RegisterForm from "../components/organisms/RegisterForm.jsx";
import Button from "../../../components/atoms/Button.jsx";
import { toUserMessage } from "../services/authErrors.js";

// Page: sends the registration, then hands control back so the user can log in.
export default function RegisterPage({ authApi, onRegistered, onGoToLogin }) {
    const [submitting, setSubmitting] = useState(false);
    const [serverError, setServerError] = useState("");

    async function handleRegister(details) {
        setSubmitting(true);
        setServerError("");
        try {
            await authApi.register(details);
            onRegistered(details.email);
        } catch (error) {
            setServerError(toUserMessage(error));
        } finally {
            setSubmitting(false);
        }
    }

    return (
        <AuthLayout
            title="Create your LMS account"
            footer={
                <p>
                    Already have an account? <Button onClick={onGoToLogin}>Log in</Button>
                </p>
            }
        >
            <RegisterForm onSubmit={handleRegister} submitting={submitting} serverError={serverError} />
        </AuthLayout>
    );
}
