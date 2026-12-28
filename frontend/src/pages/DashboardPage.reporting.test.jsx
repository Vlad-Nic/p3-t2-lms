import { render, screen, within } from "@testing-library/react";
import { useAuth } from "../features/identity/auth/AuthContext.jsx";
import { enrollmentService } from "../features/enrollments/services/enrollmentService.js";
import DashboardPage from "./DashboardPage.jsx";

let mockUseMockApi = false;
jest.mock("../config/apiConfig.js", () => ({
    ...jest.requireActual("../config/apiConfig.js"),
    get USE_MOCK_API() { return mockUseMockApi; },
}));

jest.mock("../features/identity/auth/AuthContext.jsx", () => ({
    useAuth: jest.fn(),
}));

jest.mock("../features/enrollments/services/enrollmentService.js", () => ({
    enrollmentService: { getEnrollments: jest.fn() },
}));

beforeEach(() => {
    mockUseMockApi = false;
    enrollmentService.getEnrollments.mockReset();
});

function signIn(roles) {
    useAuth.mockReturnValue({ user: { id: 7, firstName: "Casey", roles } });
}

it("calculates the completion summary from the signed-in learner's enrollments", async () => {
    signIn(["LEARNER"]);
    enrollmentService.getEnrollments.mockResolvedValue([
        { id: 10, status: "CONFIRMED" },
        { id: 11, status: "COMPLETED" },
        { id: 12, status: "COMPLETED" },
        { id: 13, status: "CANCELLED" },
    ]);

    render(<DashboardPage />);

    expect(await screen.findByText("67%")).toBeVisible();
    expect(within(screen.getByRole("region", { name: "Enrolled courses" })).getByText("3")).toBeVisible();
    expect(within(screen.getByRole("region", { name: "Completed courses" })).getByText("2")).toBeVisible();
    expect(enrollmentService.getEnrollments).toHaveBeenCalledTimes(1);
});

it("shows zero percent when the learner has no enrollments", async () => {
    signIn(["LEARNER"]);
    enrollmentService.getEnrollments.mockResolvedValue([]);

    render(<DashboardPage />);

    expect(await screen.findByText("0%")).toBeVisible();
    expect(screen.getByText("You haven't enrolled in any courses yet.")).toBeVisible();
});

it("shows an error if the learner's enrollments fail to load", async () => {
    signIn(["LEARNER"]);
    enrollmentService.getEnrollments.mockRejectedValue(new Error("Request failed"));

    render(<DashboardPage />);

    expect(await screen.findByRole("alert")).toHaveTextContent("Your completion summary is unavailable.");
});

it("uses preview completion data in mock mode without requesting enrollments", () => {
    mockUseMockApi = true;
    signIn(["LEARNER"]);
    render(<DashboardPage />);

    expect(screen.getByText("75%")).toBeVisible();
    expect(screen.getByText("Completion summary uses sample data.")).toBeVisible();
    expect(enrollmentService.getEnrollments).not.toHaveBeenCalled();
});

it.each(["ADMIN", "TRAINER"])("avoids requesting a learner summary for %s", (role) => {
    signIn([role]);

    render(<DashboardPage />);

    expect(screen.queryByRole("heading", { name: "My completion summary" })).not.toBeInTheDocument();
    expect(enrollmentService.getEnrollments).not.toHaveBeenCalled();
});
