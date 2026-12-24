import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import App from "../../../App.jsx";
import { createMockAuthApi } from "../../identity/mocks/authMock.js";
import { clearSession, saveSession } from "../../identity/services/session.js";
import { apiClient } from "../../../services/apiClient.js";

const emptyPage = { content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 };

beforeEach(() => {
    jest.spyOn(apiClient, "get").mockImplementation((path) => {
        if (path === "/notifications") return Promise.resolve([]);
        if (path.startsWith("/notifications?")) return Promise.resolve({ ...emptyPage, size: 20 });
        if (path === "/notifications/unread-count") return Promise.resolve({ unread: 0 });
        if (path.startsWith("/admin/reviews?")) return Promise.resolve(emptyPage);
        return Promise.reject(new Error(`Unexpected ${path}`));
    });
});

afterEach(() => {
    jest.restoreAllMocks();
    clearSession();
});

function renderAt(roles) {
    saveSession({ accessToken: "t", user: { id: 1, firstName: "Alice", roles } });
    render(
        <MemoryRouter initialEntries={["/admin/reviews"]}>
            <App authApi={createMockAuthApi()} />
        </MemoryRouter>,
    );
}

test("an admin can open the moderation page from the nav", async () => {
    renderAt(["ADMIN"]);
    expect(screen.getByRole("heading", { level: 1, name: "Review moderation" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Review moderation" })).toHaveAttribute("href", "/admin/reviews");
    expect(await screen.findByText("No reviews yet.")).toBeInTheDocument();
    expect(apiClient.get).toHaveBeenCalledWith("/admin/reviews?page=0&size=10");
    expect(await screen.findByRole("button", { name: "Notifications, 0 unread" })).toBeInTheDocument();
});

test("a learner is kept out of the moderation page", async () => {
    renderAt(["LEARNER"]);
    expect(screen.queryByRole("heading", { name: "Review moderation" })).not.toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Review moderation" })).not.toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "403 - Access denied" })).toBeInTheDocument();
    expect(apiClient.get).not.toHaveBeenCalledWith(expect.stringMatching(/^\/admin\/reviews/));
});
