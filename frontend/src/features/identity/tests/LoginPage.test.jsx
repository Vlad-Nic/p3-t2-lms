import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import LoginPage from "../pages/LoginPage.jsx";
import { mockAuthApi } from "../mocks/authMock.js";
import { loadSession, clearSession } from "../services/session.js";

afterEach(() => clearSession());

function login(email, password) {
    fireEvent.change(screen.getByLabelText("Email"), { target: { value: email } });
    fireEvent.change(screen.getByLabelText("Password"), { target: { value: password } });
    fireEvent.click(screen.getByRole("button", { name: "Log in" }));
}

test("valid credentials store the session and report the user", async () => {
    const onLoggedIn = jest.fn();
    render(<LoginPage authApi={mockAuthApi} onLoggedIn={onLoggedIn} />);

    login("learner1@lms.dev", "Password123!");

    await waitFor(() => expect(onLoggedIn).toHaveBeenCalledTimes(1));
    expect(onLoggedIn.mock.calls[0][0]).toMatchObject({ email: "learner1@lms.dev", roles: ["LEARNER"] });
    expect(loadSession().accessToken).toBe("mock-token-7");
});

test("wrong password shows a generic error and stores nothing", async () => {
    const onLoggedIn = jest.fn();
    render(<LoginPage authApi={mockAuthApi} onLoggedIn={onLoggedIn} />);

    login("learner1@lms.dev", "wrong");

    expect(await screen.findByRole("alert")).toHaveTextContent("Invalid email or password.");
    expect(onLoggedIn).not.toHaveBeenCalled();
    expect(loadSession()).toBeNull();
});

test("inactive account shows the inactive message", async () => {
    render(<LoginPage authApi={mockAuthApi} onLoggedIn={jest.fn()} />);

    login("inactive@lms.dev", "Password123!");

    expect(await screen.findByRole("alert")).toHaveTextContent("This account is inactive.");
});

test("unexpected failures show a generic message", async () => {
    const brokenApi = { login: jest.fn().mockRejectedValue(new Error("network down")) };
    render(<LoginPage authApi={brokenApi} onLoggedIn={jest.fn()} />);

    login("learner1@lms.dev", "Password123!");

    expect(await screen.findByRole("alert")).toHaveTextContent("Something went wrong.");
});
