import { render, screen, fireEvent, act } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import LearnerAttemptHistoryPage from "../pages/LearnerAttemptHistoryPage.jsx";
import { assessmentService } from "../services/assessmentService.js";
import { getCourse } from "../../courses/services/courseApi.js";
jest.mock("../../../config/apiConfig.js", () => ({ USE_MOCK_API: false }));
jest.mock("../../courses/services/courseApi.js", () => ({ getCourse: jest.fn() }));
jest.mock("../services/assessmentService.js", () => ({ assessmentService: { getMyAttempts: jest.fn(), getAttemptDetails: jest.fn() } }));
const attempt = { id: 5, assessmentId: 2, assessmentTitle: "Past quiz", courseId: 77, score: 9, maxScore: 10, percentage: 90, passed: true, passingPercentage: 70, submittedAt: "2026-12-01T12:00:00" };
beforeEach(() => {
    jest.resetAllMocks();
    getCourse.mockResolvedValue({ id: 77, title: "Java Fundamentals", description: "Practice Java" });
    assessmentService.getMyAttempts.mockResolvedValue([attempt]);
    assessmentService.getAttemptDetails.mockResolvedValue({ attempt, answers: [] });
});
function open(onBackToLearning = jest.fn()) { render(<MemoryRouter><LearnerAttemptHistoryPage onBackToLearning={onBackToLearning} /></MemoryRouter>); }
test("history does not depend on active enrollments or published assessments", async () => {
    open();
    expect(await screen.findByText("Past quiz")).toBeInTheDocument();
    expect(screen.getByText("Java Fundamentals")).toBeInTheDocument();
    expect(getCourse).toHaveBeenCalledWith(77);
    fireEvent.click(screen.getByRole("button", { name: "View attempt" }));
    expect(await screen.findByText("Assessment passed")).toBeInTheDocument();
    expect(assessmentService.getAttemptDetails).toHaveBeenCalledWith(5);
    expect(screen.queryByRole("button", { name: "Retake assessment" })).not.toBeInTheDocument();
});
test("history list failure can be retried", async () => {
    assessmentService.getMyAttempts.mockRejectedValueOnce(new Error("Unavailable"));
    open(); expect(await screen.findByRole("alert")).toHaveTextContent("Unavailable");
    fireEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(await screen.findByText("Past quiz")).toBeInTheDocument();
});
test("history detail failure preserves the list", async () => {
    assessmentService.getAttemptDetails.mockRejectedValueOnce(new Error("Unavailable"));
    open(); fireEvent.click(await screen.findByRole("button", { name: "View attempt" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Unavailable");
    expect(screen.getByText("Past quiz")).toBeInTheDocument();
});
test("history has an empty state", async () => {
    assessmentService.getMyAttempts.mockResolvedValue([]);
    open(); expect(await screen.findByText("No assessments attempted yet.")).toBeInTheDocument();
});

test("returns to the existing My Learning view without navigating to a new route", async () => {
    const back = jest.fn();
    open(back);
    await screen.findByText("Past quiz");
    fireEvent.click(screen.getByRole("button", { name: "Back to My Learning" }));
    expect(back).toHaveBeenCalledTimes(1);
});

test("looks up a repeated course once and keeps both attempts", async () => {
    assessmentService.getMyAttempts.mockResolvedValue([attempt, { ...attempt, id: 6 }]);
    open();
    expect(await screen.findAllByText("Java Fundamentals")).toHaveLength(2);
    expect(getCourse).toHaveBeenCalledTimes(1);
    const buttons = screen.getAllByRole("button", { name: "View attempt" });
    expect(buttons).toHaveLength(2);
    buttons.forEach(button => expect(button).toHaveClass("m4-attempt-action"));
    fireEvent.click(buttons[1]);
    expect(await screen.findByText("Assessment passed")).toBeInTheDocument();
    expect(assessmentService.getAttemptDetails).toHaveBeenCalledWith(6);
});
test("keeps history accessible when course details are no longer visible", async () => {
    getCourse.mockRejectedValueOnce(new Error("Not found"));
    open();
    expect(await screen.findByText("Course #77")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "View attempt" })).toBeEnabled();
});


test("renders legacy history without course or assessment titles", async () => {
    assessmentService.getMyAttempts.mockResolvedValue([{ ...attempt, courseId: null, assessmentTitle: null, passed: false }]);
    open();
    expect(await screen.findByText("Assessment #2")).toBeInTheDocument();
    expect(getCourse).not.toHaveBeenCalled();
    expect(screen.getByText("Not passed")).toBeInTheDocument();
});
test("uses a friendly fallback when loading history rejects without a message", async () => {
    assessmentService.getMyAttempts.mockRejectedValue(null);
    open();
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load attempt history.");
});
test("uses a friendly fallback when loading an attempt rejects without a message", async () => {
    assessmentService.getAttemptDetails.mockRejectedValue(null);
    open();
    fireEvent.click(await screen.findByRole("button", { name: "View attempt" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load attempt details.");
    expect(screen.getByText("Past quiz")).toBeInTheDocument();
});
test("prevents duplicate detail requests and returns to the history list", async () => {
    let resolve;
    assessmentService.getAttemptDetails.mockReturnValue(new Promise(r => { resolve = r; }));
    open();
    const view = await screen.findByRole("button", { name: "View attempt" });
    fireEvent.click(view);
    expect(view).toBeDisabled();
    expect(screen.getByRole("button", { name: "Back to My Learning" })).toBeDisabled();
    fireEvent.click(view);
    expect(assessmentService.getAttemptDetails).toHaveBeenCalledTimes(1);
    await act(async () => resolve({ attempt, answers: [] }));
    fireEvent.click(screen.getByRole("button", { name: "Back to assessments" }));
    expect(screen.getByText("Past quiz")).toBeInTheDocument();
});
test("does not fetch course metadata for a history request resolved after unmount", async () => {
    let resolve;
    assessmentService.getMyAttempts.mockReturnValue(new Promise(r => { resolve = r; }));
    const { unmount } = render(<MemoryRouter><LearnerAttemptHistoryPage onBackToLearning={jest.fn()} /></MemoryRouter>);
    unmount();
    await act(async () => resolve([attempt]));
    expect(getCourse).not.toHaveBeenCalled();
});
