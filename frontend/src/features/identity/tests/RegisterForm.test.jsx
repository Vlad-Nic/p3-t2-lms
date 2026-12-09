import { render, screen, fireEvent } from "@testing-library/react";
import RegisterForm, { validateRegister } from "../components/organisms/RegisterForm.jsx";

const VALID = {
    firstName: "Kervin",
    lastName: "Benoit",
    email: "kervin@lms.dev",
    password: "Secret123",
    confirmPassword: "Secret123",
};

function fill(values) {
    fireEvent.change(screen.getByLabelText("First name"), { target: { value: values.firstName } });
    fireEvent.change(screen.getByLabelText("Last name"), { target: { value: values.lastName } });
    fireEvent.change(screen.getByLabelText("Email"), { target: { value: values.email } });
    fireEvent.change(screen.getByLabelText("Password"), { target: { value: values.password } });
    fireEvent.change(screen.getByLabelText("Confirm password"), { target: { value: values.confirmPassword } });
}

test("empty form shows every required-field error and does not submit", () => {
    const onSubmit = jest.fn();
    render(<RegisterForm onSubmit={onSubmit} />);

    fireEvent.click(screen.getByRole("button", { name: "Create account" }));

    expect(screen.getByText("First name is required.")).toBeInTheDocument();
    expect(screen.getByText("Last name is required.")).toBeInTheDocument();
    expect(screen.getByText("Email is required.")).toBeInTheDocument();
    expect(screen.getByText("Password is required.")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
});

test("submits trimmed names, lower-cased email and the password (no confirm field)", () => {
    const onSubmit = jest.fn();
    render(<RegisterForm onSubmit={onSubmit} />);

    fill({ ...VALID, firstName: " Kervin ", email: " Kervin@LMS.dev " });
    fireEvent.click(screen.getByRole("button", { name: "Create account" }));

    expect(onSubmit).toHaveBeenCalledWith({
        firstName: "Kervin",
        lastName: "Benoit",
        email: "kervin@lms.dev",
        password: "Secret123",
    });
});

test("shows the server error and disables the button while submitting", () => {
    render(<RegisterForm onSubmit={jest.fn()} submitting serverError="An account with this email already exists." />);

    expect(screen.getByRole("alert")).toHaveTextContent("already exists");
    expect(screen.getByRole("button", { name: "Creating account..." })).toBeDisabled();
});

test.each([
    [{ email: "nope" }, "email", "Enter a valid email address."],
    [{ password: "short1", confirmPassword: "short1" }, "password", "Use at least 8 characters, including a letter and a number."],
    [{ password: "lettersonly", confirmPassword: "lettersonly" }, "password", "Use at least 8 characters, including a letter and a number."],
    [{ password: "12345678", confirmPassword: "12345678" }, "password", "Use at least 8 characters, including a letter and a number."],
    [{ confirmPassword: "Different1" }, "confirmPassword", "Passwords do not match."],
])("validateRegister flags %o", (override, field, message) => {
    expect(validateRegister({ ...VALID, ...override })[field]).toBe(message);
});

test("validateRegister accepts valid details", () => {
    expect(validateRegister(VALID)).toEqual({});
});
