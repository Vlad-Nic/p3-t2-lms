import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import App from "../../../App.jsx";
import { createMockAuthApi } from "../../identity/mocks/authMock.js";
import { clearSession, saveSession } from "../../identity/services/session.js";

jest.mock("../../enrollments/services/enrollmentService.js", () => ({
    enrollmentService: {
        getEnrollments: jest.fn().mockResolvedValue([
            { id: 25, learnerId: 8, courseId: 101, status: "COMPLETED", enrolledAt: "2026-12-01T10:00:00Z" },
        ]),
        enroll: jest.fn(),
        cancelEnrollment: jest.fn(),
    },
}));

jest.mock("../../enrollments/services/enrollmentCourseService.js", () => ({
    ...jest.requireActual("../../enrollments/services/enrollmentCourseService.js"),
    loadEnrollmentCourses: jest.fn().mockResolvedValue([
        { id: 101, title: "Java Fundamentals", category: "Java", description: "Variables and loops." },
    ]),
}));

jest.mock("../services/reviewApi.js", () => ({
    getCourseRating: jest.fn().mockResolvedValue({ courseId: 101, averageRating: 0, reviewCount: 0 }),
    getCourseReviews: jest.fn().mockResolvedValue({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 }),
    getMyEnrollments: jest.fn().mockResolvedValue([{ id: 25, courseId: 101, status: "COMPLETED" }]),
    getMyReview: jest.fn().mockRejectedValue({ status: 404 }),
    createReview: jest.fn(),
    getReviewsForModeration: jest.fn().mockResolvedValue({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 }),
    getCourseTitle: jest.fn().mockResolvedValue(null),
    moderateReview: jest.fn(),
}));

afterEach(() => clearSession());

test("a learner goes from My learning to the review form for a completed course", async () => {
    saveSession({ accessToken: "t", user: { id: 8, firstName: "Lara", roles: ["LEARNER"] } });
    render(
        <MemoryRouter initialEntries={["/my-learning"]}>
            <App authApi={createMockAuthApi()} />
        </MemoryRouter>,
    );

    await userEvent.click(await screen.findByRole("button", { name: "Leave a review" }));

    expect(await screen.findByRole("heading", { level: 1, name: "Course reviews" })).toBeInTheDocument();
    expect(await screen.findByRole("form", { name: "Leave a review" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Back to course" })).toHaveAttribute("href", "/courses/101");
});
