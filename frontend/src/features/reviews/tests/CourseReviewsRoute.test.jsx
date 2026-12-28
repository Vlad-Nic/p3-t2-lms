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
        if (path.endsWith("/rating")) return Promise.resolve({ courseId: "5", averageRating: 0, reviewCount: 0 });
        if (path.includes("/reviews?")) return Promise.resolve(emptyPage);
        if (path === "/enrollments") return Promise.resolve([]);
        return Promise.reject(new Error(`Unexpected ${path}`));
    });
});

afterEach(() => {
    jest.restoreAllMocks();
    clearSession();
});

test("a logged-in user can open a course's reviews page", async () => {
    saveSession({ accessToken: "t", user: { id: 7, firstName: "Liam", roles: ["LEARNER"] } });
    render(
        <MemoryRouter initialEntries={["/courses/5/reviews"]}>
            <App authApi={createMockAuthApi()} />
        </MemoryRouter>,
    );

    expect(screen.getByRole("heading", { level: 1, name: "Course reviews" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Back to course" })).toHaveAttribute("href", "/courses/5");
    expect(await screen.findByText(/No reviews yet\. Be the first/)).toBeInTheDocument();
    expect(await screen.findByText("Enroll in this course to leave a review.")).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: "Notifications, 0 unread" })).toBeInTheDocument();
});
