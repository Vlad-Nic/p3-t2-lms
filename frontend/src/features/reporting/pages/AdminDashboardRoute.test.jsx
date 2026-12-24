import { act, render, screen, within } from "@testing-library/react";
import { apiClient } from "../../../services/apiClient.js";
import { useAuth } from "../../identity/auth/AuthContext.jsx";
import AdminDashboardRoute from "./AdminDashboardRoute.jsx";

let mockUseMockApi = false;
jest.mock("../../../config/apiConfig.js", () => ({
    ...jest.requireActual("../../../config/apiConfig.js"),
    get USE_MOCK_API() { return mockUseMockApi; },
}));
jest.mock("../../identity/auth/AuthContext.jsx", () => ({ useAuth: jest.fn() }));

const currentSummary = { totalNotifications: 8, unreadNotifications: 2, notificationsByType: { ENROLLMENT_CONFIRMED: 8 } };

function signIn(id) {
    useAuth.mockReturnValue({ user: { id, roles: ["ADMIN"] } });
}

function mockGet({ summary, users = () => Promise.resolve({ items: [], totalItems: 14 }),
    courses = () => Promise.resolve({ content: [], totalElements: 6 }) }) {
    return jest.spyOn(apiClient, "get").mockImplementation((path) => {
        if (path === "/admin/reports/summary") return summary();
        if (path === "/admin/users?page=0&size=1") return users();
        if (path === "/courses/manage?page=0&size=1") return courses();
        return Promise.reject(new Error(`Unexpected ${path}`));
    });
}

function card(name) {
    return within(screen.getByRole("region", { name }));
}

beforeEach(() => {
    mockUseMockApi = false;
    signIn(1);
});

afterEach(() => jest.restoreAllMocks());

it("loads the M6 summary and the user and course totals", async () => {
    const get = mockGet({ summary: () => Promise.resolve(currentSummary) });
    render(<AdminDashboardRoute />);

    expect(within(await screen.findByRole("region", { name: "Unread" })).getByText("2")).toBeVisible();
    expect(card("Users").getByText("14")).toBeVisible();
    expect(card("Courses").getByText("6")).toBeVisible();
    expect(get).toHaveBeenCalledWith("/admin/reports/summary");
    expect(get).toHaveBeenCalledWith("/admin/users?page=0&size=1");
    expect(get).toHaveBeenCalledWith("/courses/manage?page=0&size=1");
});

it("marks only the user total unavailable when identity-service fails", async () => {
    mockGet({
        summary: () => Promise.resolve(currentSummary),
        users: () => Promise.reject(new Error("identity down")),
    });
    render(<AdminDashboardRoute />);

    expect(within(await screen.findByRole("region", { name: "Users" })).getByText("Unavailable")).toBeVisible();
    expect(card("Courses").getByText("6")).toBeVisible();
    expect(card("Notifications sent").getByText("8")).toBeVisible();
});

it("marks only the course total unavailable when the response has no total", async () => {
    mockGet({
        summary: () => Promise.resolve(currentSummary),
        courses: () => Promise.resolve({ content: [] }),
    });
    render(<AdminDashboardRoute />);

    expect(within(await screen.findByRole("region", { name: "Courses" })).getByText("Unavailable")).toBeVisible();
    expect(card("Users").getByText("14")).toBeVisible();
});

it("ignores the previous account's result when the signed-in user changes", async () => {
    let resolvePrevious;
    const previous = new Promise((resolve) => { resolvePrevious = resolve; });
    const summaries = [() => previous, () => Promise.resolve(currentSummary)];
    const get = mockGet({ summary: () => summaries.shift()() });
    const { rerender } = render(<AdminDashboardRoute />);
    expect(screen.getByRole("status")).toHaveTextContent("Loading dashboard metrics");

    signIn(2);
    rerender(<AdminDashboardRoute />);
    expect(within(await screen.findByRole("region", { name: "Notifications sent" })).getByText("8")).toBeVisible();

    await act(async () => resolvePrevious({ ...currentSummary, totalNotifications: 21 }));
    expect(card("Notifications sent").getByText("8")).toBeVisible();
    expect(screen.queryByText("21")).not.toBeInTheDocument();
    expect(get.mock.calls.filter(([path]) => path === "/admin/reports/summary")).toHaveLength(2);
});

it("shows an error if the admin summary request fails", async () => {
    mockGet({ summary: () => Promise.reject(new Error("Report request failed")) });
    render(<AdminDashboardRoute />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Dashboard metrics are unavailable.");
    expect(screen.queryByRole("region", { name: "Users" })).not.toBeInTheDocument();
});

it("uses preview totals in mock mode without requesting anything", () => {
    mockUseMockApi = true;
    const get = jest.spyOn(apiClient, "get").mockResolvedValue(currentSummary);
    render(<AdminDashboardRoute />);

    expect(card("Notifications sent").getByText("120")).toBeVisible();
    expect(card("Users").getByText("48")).toBeVisible();
    expect(get).not.toHaveBeenCalled();
});
