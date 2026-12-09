import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import RegisterPage from "../pages/RegisterPage.jsx";
import { createMockAuthApi } from "../mocks/authMock.js";

function register(email) {
    fireEvent.change(screen.getByLabelText("First name"), { target: { value: "New" } });
    fireEvent.change(screen.getByLabelText("Last name"), { target: { value: "Learner" } });
    fireEvent.change(screen.getByLabelText("Email"), { target: { value: email } });
    fireEvent.change(screen.getByLabelText("Password"), { target: { value: "Secret123" } });
    fireEvent.change(screen.getByLabelText("Confirm password"), { target: { value: "Secret123" } });
    fireEvent.click(screen.getByRole("button", { name: "Create account" }));
}

test("a new email registers and reports the email upward", async () => {
    const onRegistered = jest.fn();
    render(<RegisterPage authApi={createMockAuthApi()} onRegistered={onRegistered} onGoToLogin={jest.fn()} />);

    register("new.learner@lms.dev");

    await waitFor(() => expect(onRegistered).toHaveBeenCalledWith("new.learner@lms.dev"));
});

test("an existing email shows the duplicate-account message (409)", async () => {
    const onRegistered = jest.fn();
    render(<RegisterPage authApi={createMockAuthApi()} onRegistered={onRegistered} onGoToLogin={jest.fn()} />);

    register("learner1@lms.dev");

    expect(await screen.findByRole("alert")).toHaveTextContent("An account with this email already exists.");
    expect(onRegistered).not.toHaveBeenCalled();
});

test("the Log in button goes back to the login screen", () => {
    const onGoToLogin = jest.fn();
    render(<RegisterPage authApi={createMockAuthApi()} onRegistered={jest.fn()} onGoToLogin={onGoToLogin} />);

    fireEvent.click(screen.getByRole("button", { name: "Log in" }));

    expect(onGoToLogin).toHaveBeenCalled();
});
