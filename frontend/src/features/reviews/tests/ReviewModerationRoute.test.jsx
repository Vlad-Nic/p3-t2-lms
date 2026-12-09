import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import App from "../../../App.jsx";
import { createMockAuthApi } from "../../identity/mocks/authMock.js";
import { clearSession, saveSession } from "../../identity/services/session.js";

afterEach(() => clearSession());

function renderAt(roles) {
    saveSession({ accessToken: "t", user: { id: 1, firstName: "Alice", roles } });
    render(
        <MemoryRouter initialEntries={["/admin/reviews"]}>
            <App authApi={createMockAuthApi()} />
        </MemoryRouter>,
    );
}

test("an admin can open the moderation page from the nav", () => {
    renderAt(["ADMIN"]);
    expect(screen.getByRole("heading", { level: 1, name: "Review moderation" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Review moderation" })).toHaveAttribute("href", "/admin/reviews");
});

test("a learner is kept out of the moderation page", () => {
    renderAt(["LEARNER"]);
    expect(screen.queryByRole("heading", { name: "Review moderation" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Review moderation" })).not.toBeInTheDocument();
});
