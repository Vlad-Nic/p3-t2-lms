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

const currentSummary = { totalUsers: 8, totalCourses: 4, totalEnrolments: 2, totalCompletions: 1 };

function signIn(id) {
    useAuth.mockReturnValue({ user: { id, roles: ["ADMIN"] } });
}

beforeEach(() => {
    mockUseMockApi = false;
    signIn(1);
});

afterEach(() => jest.restoreAllMocks());

it("ignores the previous account's result when the signed-in user changes", async () => {
    let resolvePrevious;
    const previous = new Promise((resolve) => { resolvePrevious = resolve; });
    const get = jest.spyOn(apiClient, "get")
        .mockReturnValueOnce(previous)
        .mockResolvedValueOnce(currentSummary);
    const { rerender } = render(<AdminDashboardRoute />);
    expect(screen.getByRole("status")).toHaveTextContent("Loading dashboard metrics");

    signIn(2);
    rerender(<AdminDashboardRoute />);
    expect(within(await screen.findByRole("region", { name: "Users" })).getByText("8")).toBeVisible();

    await act(async () => resolvePrevious({ ...currentSummary, totalUsers: 21 }));
    expect(within(screen.getByRole("region", { name: "Users" })).getByText("8")).toBeVisible();
    expect(screen.queryByText("21")).not.toBeInTheDocument();
    expect(get).toHaveBeenCalledTimes(2);
});

it("shows an error if the admin summary request fails", async () => {
    jest.spyOn(apiClient, "get").mockRejectedValue(new Error("Report request failed"));
    render(<AdminDashboardRoute />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Dashboard metrics are unavailable.");
    expect(screen.queryByRole("region", { name: "Users" })).not.toBeInTheDocument();
});

it("uses preview totals in mock mode without requesting the admin report", () => {
    mockUseMockApi = true;
    const get = jest.spyOn(apiClient, "get").mockResolvedValue(currentSummary);
    render(<AdminDashboardRoute />);

    expect(within(screen.getByRole("region", { name: "Users" })).getByText("120")).toBeVisible();
    expect(get).not.toHaveBeenCalled();
});
