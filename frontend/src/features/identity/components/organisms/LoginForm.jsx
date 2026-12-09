import { useState } from "react";
import Button from "../../../../components/atoms/Button.jsx";
import FormField from "../molecules/FormField.jsx";

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function validateLogin({ email, password }) {
    const errors = {};
    if (!email.trim()) {
        errors.email = "Email is required.";
    } else if (!EMAIL_PATTERN.test(email.trim())) {
        errors.email = "Enter a valid email address.";
    }
    if (!password) {
        errors.password = "Password is required.";
    }
    return errors;
}

// Organism: login form with client-side validation.
// It does not call the API itself; the page passes onSubmit.
export default function LoginForm({ onSubmit, submitting = false, serverError }) {
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [errors, setErrors] = useState({});

    function handleSubmit(event) {
        event.preventDefault();
        const found = validateLogin({ email, password });
        setErrors(found);
        if (Object.keys(found).length === 0) {
            onSubmit({ email: email.trim().toLowerCase(), password });
        }
    }

    return (
        <form onSubmit={handleSubmit} noValidate aria-label="Log in">
            {serverError && <p role="alert">{serverError}</p>}
            <FormField
                id="email"
                label="Email"
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                error={errors.email}
                autoComplete="username"
            />
            <FormField
                id="password"
                label="Password"
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                error={errors.password}
                autoComplete="current-password"
            />
            <Button type="submit" disabled={submitting}>
                {submitting ? "Logging in..." : "Log in"}
            </Button>
        </form>
    );
}
