import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import App from "../../../App.jsx";
import { createMockAuthApi } from "../../identity/mocks/authMock.js";
import { clearSession, saveSession } from "../../identity/services/session.js";

afterEach(() => clearSession());

test("a logged-in user can open a course's reviews page", () => {
    saveSession({ accessToken: "t", user: { id: 7, firstName: "Liam", roles: ["LEARNER"] } });
    render(
        <MemoryRouter initialEntries={["/courses/5/reviews"]}>
            <App authApi={createMockAuthApi()} />
        </MemoryRouter>,
    );

    expect(screen.getByRole("heading", { level: 1, name: "Course reviews" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Back to course" })).toHaveAttribute("href", "/courses/5");
});
