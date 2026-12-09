import { useState } from "react";
import Button from "../../../../components/atoms/Button.jsx";
import FormField from "../molecules/FormField.jsx";

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const EMPTY = { firstName: "", lastName: "", email: "", password: "", confirmPassword: "" };

export function validateRegister(values) {
    const errors = {};
    if (!values.firstName.trim()) errors.firstName = "First name is required.";
    if (!values.lastName.trim()) errors.lastName = "Last name is required.";
    if (!values.email.trim()) {
        errors.email = "Email is required.";
    } else if (!EMAIL_PATTERN.test(values.email.trim())) {
        errors.email = "Enter a valid email address.";
    }
    if (!values.password) {
        errors.password = "Password is required.";
    } else if (values.password.length < 8 || !/[A-Za-z]/.test(values.password) || !/\d/.test(values.password)) {
        errors.password = "Use at least 8 characters, including a letter and a number.";
    }
    if (values.confirmPassword !== values.password) {
        errors.confirmPassword = "Passwords do not match.";
    }
    return errors;
}

// Organism: registration form with client-side validation.
// New accounts always get the LEARNER role; the backend decides that, not this form.
export default function RegisterForm({ onSubmit, submitting = false, serverError }) {
    const [values, setValues] = useState(EMPTY);
    const [errors, setErrors] = useState({});

    function update(field) {
        return (event) => setValues((current) => ({ ...current, [field]: event.target.value }));
    }

    function handleSubmit(event) {
        event.preventDefault();
        const found = validateRegister(values);
        setErrors(found);
        if (Object.keys(found).length === 0) {
            onSubmit({
                firstName: values.firstName.trim(),
                lastName: values.lastName.trim(),
                email: values.email.trim().toLowerCase(),
                password: values.password,
            });
        }
    }

    return (
        <form onSubmit={handleSubmit} noValidate aria-label="Create account">
            {serverError && <p role="alert">{serverError}</p>}
            <FormField id="firstName" label="First name" value={values.firstName} onChange={update("firstName")} error={errors.firstName} autoComplete="given-name" />
            <FormField id="lastName" label="Last name" value={values.lastName} onChange={update("lastName")} error={errors.lastName} autoComplete="family-name" />
            <FormField id="email" label="Email" type="email" value={values.email} onChange={update("email")} error={errors.email} autoComplete="email" />
            <FormField id="password" label="Password" type="password" value={values.password} onChange={update("password")} error={errors.password} autoComplete="new-password" />
            <FormField id="confirmPassword" label="Confirm password" type="password" value={values.confirmPassword} onChange={update("confirmPassword")} error={errors.confirmPassword} autoComplete="new-password" />
            <Button type="submit" disabled={submitting}>
                {submitting ? "Creating account..." : "Create account"}
            </Button>
        </form>
    );
}
