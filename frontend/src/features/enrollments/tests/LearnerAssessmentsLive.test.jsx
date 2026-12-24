import { render, screen, fireEvent, act } from "@testing-library/react";
import { MemoryRouter, Routes, Route } from "react-router-dom";
import LearnerAssessmentsPage from "../pages/LearnerAssessmentsPage.jsx";
import { assessmentService } from "../services/assessmentService.js";
import { enrollmentService } from "../services/enrollmentService.js";
import { loadEnrollmentCourses } from "../services/enrollmentCourseService.js";

jest.mock("../../../config/apiConfig.js", () => ({ USE_MOCK_API: false }));
jest.mock("../services/enrollmentCourseService.js", () => ({ loadEnrollmentCourses: jest.fn() }));
jest.mock("../services/enrollmentService.js", () => ({ enrollmentService: { getEnrollments: jest.fn() } }));
jest.mock("../services/assessmentService.js", () => ({ assessmentService: {
    getPublishedAssessments: jest.fn(), getMyAttempts: jest.fn(), getLearnerAssessment: jest.fn(), getAttemptDetails: jest.fn()
} }));
const assessment = { id: 1, title: "Live quiz", description: "Practice", status: "PUBLISHED", passingPercentage: 70 };
const attempt = { id: 5, assessmentId: 1, courseId: 77, assessmentTitle: "Recorded quiz", score: 10, maxScore: 10, percentage: 100, passed: true, submittedAt: "2026-12-01T12:00:00Z" };
function open() { return render(<MemoryRouter initialEntries={["/my-learning/77/assessments"]}><Routes><Route path="/my-learning/:courseId/assessments" element={<LearnerAssessmentsPage />} /></Routes></MemoryRouter>); }
beforeEach(() => {
    jest.resetAllMocks();
    loadEnrollmentCourses.mockResolvedValue([{ id: 77, title: "Live Java" }]);
    assessmentService.getPublishedAssessments.mockResolvedValue([assessment]);
    assessmentService.getMyAttempts.mockResolvedValue([attempt]);
    enrollmentService.getEnrollments.mockResolvedValue([{id: 3, courseId: "77", status: "CONFIRMED"}]);
    assessmentService.getAttemptDetails.mockResolvedValue({ attempt: { ...attempt, passingPercentage: 70 }, answers: [] });
});
test("shows live course metadata and uses stored course IDs for history", async () => {
    open();
    expect(await screen.findByText("Live Java")).toBeInTheDocument();
    expect(await screen.findByText("Recorded quiz")).toBeInTheDocument();
    expect(loadEnrollmentCourses).toHaveBeenCalledWith([{ courseId: "77" }], false);
    expect(enrollmentService.getEnrollments).toHaveBeenCalled();
    expect(screen.queryByText(/Preview mode/)).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "View attempt" }));
    expect(await screen.findByText("Assessment passed")).toBeInTheDocument();
    expect(assessmentService.getLearnerAssessment).not.toHaveBeenCalled();
});
test.each(["missing", "failed"])("retains course ID and assessment list when course metadata is %s", async mode => {
    if (mode === "missing") loadEnrollmentCourses.mockResolvedValue([]);
    else loadEnrollmentCourses.mockRejectedValue(new Error("Offline"));
    open();
    expect(await screen.findByRole("heading", { name: "Live quiz" })).toBeInTheDocument();
    expect(screen.getByText("Course #77")).toBeInTheDocument();
});
test("falls back to a historical score if legacy question metadata is unavailable", async () => {
    assessmentService.getAttemptDetails.mockResolvedValue({ attempt, answers: [] });
    assessmentService.getLearnerAssessment.mockRejectedValue(new Error("Closed"));
    open();
    fireEvent.click(await screen.findByRole("button", { name: "View attempt" }));
    expect(await screen.findByText("Assessment passed")).toBeInTheDocument();
    expect(assessmentService.getLearnerAssessment).toHaveBeenCalledWith(1);
    expect(screen.getByText("Unavailable")).toBeInTheDocument();
});
test("shows fallback history error without blocking the available assessment", async () => {
    assessmentService.getMyAttempts.mockRejectedValue(null);
    open();
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load attempt history.");
    expect(screen.getByRole("button", { name: "Start assessment" })).toBeEnabled();
});
test("ignores late course and assessment responses after leaving the page", async () => {
    let resolveCourse, resolveList;
    loadEnrollmentCourses.mockReturnValue(new Promise(r => { resolveCourse = r; }));
    assessmentService.getPublishedAssessments.mockReturnValue(new Promise(r => { resolveList = r; }));
    const { unmount } = open();
    unmount();
    await act(async () => { resolveCourse([{ id: 77, title: "Late course" }]); resolveList([assessment]); });
    expect(assessmentService.getMyAttempts).not.toHaveBeenCalled();
});

test("completed enrollment can see history but cannot start an attempt", async () => {
 enrollmentService.getEnrollments.mockResolvedValue([{id:3,courseId:"77",status:"COMPLETED"}]);
 open();
 expect(await screen.findByRole("button",{name:"Start assessment"})).toBeDisabled();
 expect(await screen.findByRole("button",{name:"View attempt"})).toBeEnabled();
});
