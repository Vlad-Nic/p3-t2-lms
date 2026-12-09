import { render, screen, fireEvent } from "@testing-library/react";
import LoginForm, { validateLogin } from "../components/organisms/LoginForm.jsx";

function fillAndSubmit(email, password) {
    fireEvent.change(screen.getByLabelText("Email"), { target: { value: email } });
    fireEvent.change(screen.getByLabelText("Password"), { target: { value: password } });
    fireEvent.click(screen.getByRole("button", { name: "Log in" }));
}

test("shows required-field errors and does not submit when the form is empty", () => {
    const onSubmit = jest.fn();
    render(<LoginForm onSubmit={onSubmit} />);

    fireEvent.click(screen.getByRole("button", { name: "Log in" }));

    expect(screen.getByText("Email is required.")).toBeInTheDocument();
    expect(screen.getByText("Password is required.")).toBeInTheDocument();
    expect(screen.getByLabelText("Email")).toHaveAttribute("aria-invalid", "true");
    expect(onSubmit).not.toHaveBeenCalled();
});

test("rejects a badly formatted email", () => {
    const onSubmit = jest.fn();
    render(<LoginForm onSubmit={onSubmit} />);

    fillAndSubmit("not-an-email", "Password123!");

    expect(screen.getByText("Enter a valid email address.")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
});

test("submits trimmed, lower-cased email and the password", () => {
    const onSubmit = jest.fn();
    render(<LoginForm onSubmit={onSubmit} />);

    fillAndSubmit("  Learner1@LMS.dev ", "Password123!");

    expect(onSubmit).toHaveBeenCalledWith({ email: "learner1@lms.dev", password: "Password123!" });
});

test("shows the server error as an alert and disables the button while submitting", () => {
    render(<LoginForm onSubmit={jest.fn()} submitting serverError="Invalid email or password." />);

    expect(screen.getByRole("alert")).toHaveTextContent("Invalid email or password.");
    expect(screen.getByRole("button", { name: "Logging in..." })).toBeDisabled();
});

test("validateLogin returns no errors for valid input", () => {
    expect(validateLogin({ email: "a@b.co", password: "x" })).toEqual({});
});
