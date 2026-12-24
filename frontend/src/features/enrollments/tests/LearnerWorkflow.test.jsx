import { render, screen, fireEvent, act } from "@testing-library/react";
import LearnerAssessmentsPage from "../pages/LearnerAssessmentsPage.jsx";
import AssessmentAttempt from "../components/organisms/AssessmentAttempt.jsx";
import AssessmentResult from "../components/organisms/AssessmentResult.jsx";
import { assessmentService } from "../services/assessmentService.js";
import { enrollmentService } from "../services/enrollmentService.js";
import { useNavigate, useParams } from "react-router-dom";

jest.mock("react-router-dom", () => ({ ...jest.requireActual("react-router-dom"), useNavigate: jest.fn(), useParams: jest.fn() }));
jest.mock("../../../config/apiConfig.js", () => ({ USE_MOCK_API: true }));
jest.mock("../services/enrollmentService.js", () => ({ enrollmentService: { getEnrollments: jest.fn() } }));
jest.mock("../services/assessmentService.js", () => ({ assessmentService: {
    getPublishedAssessments: jest.fn(), getMyAttempts: jest.fn(), getAssessmentAttempts: jest.fn(), getLearnerAssessment: jest.fn(), submitAssessment: jest.fn(), getAttemptDetails: jest.fn()
} }));
const assessment = { id: 1, courseId: 101, title: "Java Quiz", description: "Practice Java", status: "PUBLISHED", passingPercentage: 70 };
const detail = { assessment, questions: [
    { id: 11, questionText: "First question", points: 10, options: [{ id: 21, optionText: "Alpha" }, { id: 22, optionText: "Beta" }] },
    { id: 12, questionText: "Second question", points: 10, options: [{ id: 23, optionText: "Gamma" }, { id: 24, optionText: "Delta" }] }
] };
const attempt = { id: 51, assessmentId: 1, enrollmentId: 7, learnerId: 3, score: 10, maxScore: 20, percentage: 50, passed: false, submittedAt: "2026-12-01T10:00:00Z" };
const result = { attempt, answers: [{ id: 1, questionId: 11, selectedOptionId: 21, awardedPoints: 10 }, { id: 2, questionId: 12, selectedOptionId: 23, awardedPoints: 0 }] };
const button = name => screen.getByRole("button", { name });
const click = name => fireEvent.click(button(name));
const navigate = jest.fn();
function pending() { let resolve; const promise = new Promise(r => { resolve = r; }); return { promise, resolve }; }
beforeEach(() => {
    jest.resetAllMocks();
    useParams.mockReturnValue({ courseId: "101" });
    useNavigate.mockReturnValue(navigate);
    assessmentService.getPublishedAssessments.mockResolvedValue([assessment]);
    assessmentService.getMyAttempts.mockResolvedValue([]);
    assessmentService.getAssessmentAttempts.mockResolvedValue([]);
    assessmentService.getLearnerAssessment.mockResolvedValue(detail);
    assessmentService.submitAssessment.mockResolvedValue(result);
    assessmentService.getAttemptDetails.mockResolvedValue(result);
    enrollmentService.getEnrollments.mockResolvedValue([{ id: 7, courseId: 101 }, { id: 8, courseId: 102 }]);
});
async function loaded() { render(<LearnerAssessmentsPage />); await screen.findByRole("heading", { name: "Java Quiz" }); }
async function start() { await loaded(); click("Start assessment"); await screen.findByText("First question"); }
function fill() { fireEvent.click(screen.getByRole("radio", { name: "Alpha" })); click("Next question"); fireEvent.click(screen.getByRole("radio", { name: "Gamma" })); }

test("loads course assessments and course-scoped history", async () => {
    assessmentService.getMyAttempts.mockResolvedValue([attempt, { ...attempt, id: 52, assessmentId: 99 }, { ...attempt, id: 53, enrollmentId: 8 }]);
    await loaded();
    expect(assessmentService.getPublishedAssessments).toHaveBeenCalledWith(101);
    const historyButtons = screen.getAllByRole("button", { name: "View attempt" });
    expect(historyButtons).toHaveLength(2);
    historyButtons.forEach(item => expect(item).toBeEnabled());
    expect(screen.getByText("Assessment #99")).toBeInTheDocument();
});
test("shows loading and empty states", async () => {
    const p = pending(); assessmentService.getPublishedAssessments.mockReturnValue(p.promise);
    render(<LearnerAssessmentsPage />);
    expect(screen.getByRole("status", { busy: true })).toBeInTheDocument();
    await act(async () => p.resolve([]));
    expect(screen.getByText("No assessments available yet.")).toBeInTheDocument();
});
test("retries failed listing", async () => {
    assessmentService.getPublishedAssessments.mockRejectedValueOnce(null);
    render(<LearnerAssessmentsPage />);
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load assessments");
    click("Try again"); await screen.findByRole("heading", { name: "Java Quiz" });
});
test("keeps assessment listing available if history fails", async () => {
    assessmentService.getMyAttempts.mockRejectedValueOnce(new Error("History unavailable"));
    await loaded(); expect(screen.getByRole("alert")).toHaveTextContent("History unavailable");
    expect(button("Start assessment")).toBeEnabled(); click("Retry history");
    await screen.findByText("No assessments attempted yet.");
});
test("returns to My Learning", async () => { await loaded(); click("Back to My Learning"); expect(navigate).toHaveBeenCalledWith("/my-learning"); });
test("handles failed detail retrieval", async () => { assessmentService.getLearnerAssessment.mockRejectedValueOnce(null); await loaded(); click("Start assessment"); expect(await screen.findByRole("alert")).toHaveTextContent("Unable to open assessment"); });
test("rejects empty assessments", async () => { assessmentService.getLearnerAssessment.mockResolvedValueOnce({ ...detail, questions: [] }); await loaded(); click("Start assessment"); expect(await screen.findByRole("alert")).toHaveTextContent("This assessment has no questions."); });
test("preserves answers across navigation and submits in question order", async () => {
    await start(); fill(); click("Previous"); expect(screen.getByRole("radio", { name: "Alpha" })).toBeChecked();
    expect(screen.getByRole("progressbar", { name: "Assessment progress" })).toHaveAttribute("aria-valuenow", "2");
    click("Question 2"); click("Submit assessment"); await screen.findByText("Assessment not passed");
    expect(assessmentService.submitAssessment).toHaveBeenCalledWith(1, [{ questionId: 11, selectedOptionId: 21 }, { questionId: 12, selectedOptionId: 23 }]);
    click("Back to assessments"); expect(button("View attempt")).toBeEnabled();
    expect(button("View attempt")).toHaveClass("m4-attempt-action");
});
test("blocks submission until all questions are answered", async () => { await start(); click("Next question"); expect(button("Submit assessment")).toBeDisabled(); });
test("preserves answers on failed submission and permits retry", async () => {
    assessmentService.submitAssessment.mockRejectedValueOnce(null); await start(); fill(); click("Submit assessment");
    expect(await screen.findByRole("alert")).toHaveTextContent("Unable to submit assessment");
    expect(screen.getByRole("radio", { name: "Gamma" })).toBeChecked(); click("Submit assessment"); await screen.findByText("Assessment not passed");
    expect(assessmentService.submitAssessment).toHaveBeenCalledTimes(2);
});
test("disables controls while submission is pending", async () => {
    const p = pending(); assessmentService.submitAssessment.mockReturnValueOnce(p.promise); await start(); fill(); click("Submit assessment");
    expect(button("Submitting...")).toBeDisabled(); expect(button("Exit assessment")).toBeDisabled(); expect(button("Question 1")).toBeDisabled();
    await act(async () => p.resolve(result));
});
test("confirms exit before discarding answers", async () => {
    const confirm = jest.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    try { await start(); click("Exit assessment"); expect(screen.getByText("First question")).toBeInTheDocument(); click("Exit assessment"); expect(button("Start assessment")).toBeEnabled(); } finally { confirm.mockRestore(); }
});
test("retakes with a fresh answer state", async () => { await start(); fill(); click("Submit assessment"); await screen.findByText("Assessment not passed"); click("Retake assessment"); await screen.findByText("First question"); expect(screen.getByRole("radio", { name: "Alpha" })).not.toBeChecked(); });
test("opens a historical attempt without enabling retake", async () => {
    assessmentService.getMyAttempts.mockResolvedValue([attempt]); await loaded(); click("View attempt");
    await screen.findByText("Assessment not passed"); expect(assessmentService.getAttemptDetails).toHaveBeenCalledWith(51); expect(screen.queryByRole("button", { name: "Retake assessment" })).not.toBeInTheDocument();
});
test("opens a closed assessment attempt without unavailable question metadata", async () => {
    assessmentService.getMyAttempts.mockResolvedValue([{ ...attempt, assessmentId: 99 }]); assessmentService.getAttemptDetails.mockResolvedValue({ ...result, attempt: { ...attempt, assessmentId: 99 } });
    await loaded(); click("View attempt"); expect(await screen.findByText("Question #11")).toBeInTheDocument(); expect(screen.getByText("Your answer: Option #21")).toBeInTheDocument(); expect(assessmentService.getLearnerAssessment).not.toHaveBeenCalled();
});
test("handles historical retrieval errors", async () => { assessmentService.getMyAttempts.mockResolvedValue([attempt]); assessmentService.getAttemptDetails.mockRejectedValueOnce(null); await loaded(); click("View attempt"); expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load attempt details"); expect(button("View attempt")).toBeEnabled(); });
test("empty question guard prevents a render crash", () => { render(<AssessmentAttempt detail={{ ...detail, questions: [] }} />); expect(screen.getByText("No questions available.")).toBeInTheDocument(); });
test("passed result displays score and consistent point badges", () => { render(<AssessmentResult detail={detail} result={{ ...result, attempt: { ...attempt, passed: true, percentage: 100 } }} onBack={jest.fn()} onRetake={jest.fn()} />); expect(screen.getByText("Assessment passed")).toBeInTheDocument(); expect(screen.getByText("10/10 points")).toHaveClass("m4-status"); expect(screen.getByText("0/10 points")).toHaveClass("m4-failed-status"); });


test("uses backend course metadata for history even without current enrollment IDs", async () => {
    assessmentService.getMyAttempts.mockResolvedValue([{ ...attempt, courseId: 101, assessmentId: 99, assessmentTitle: "Closed quiz" }, { ...attempt, id: 52, courseId: 102 }]);
    await loaded();
    expect(screen.getByText("Closed quiz")).toBeInTheDocument();
    expect(screen.getAllByRole("button", { name: "View attempt" })).toHaveLength(1);
    expect(button("View attempt")).toBeEnabled();
    expect(enrollmentService.getEnrollments).not.toHaveBeenCalled();
});
test("renders persisted answer metadata without fetching current questions", () => {
    render(<AssessmentResult historical result={{ attempt: { ...attempt, passingPercentage: 75 }, answers: [{ ...result.answers[0], questionText: "Recorded question", selectedOptionText: "Recorded answer", maxPoints: 15 }] }} />);
    expect(screen.getByText("Recorded question")).toBeInTheDocument();
    expect(screen.getByText(/Recorded answer/)).toBeInTheDocument();
    expect(screen.getByText("10/15 points")).toBeInTheDocument();
    expect(screen.getByText("75%")).toBeInTheDocument();
    expect(screen.queryByText("Attempt ID")).not.toBeInTheDocument();
    expect(screen.queryByText("#51", { exact: true })).not.toBeInTheDocument();
});

test("multi-choice selections are submitted together and can be deselected", () => {
    const submit = jest.fn();
    render(<AssessmentAttempt detail={{ assessment, questions: [{ ...detail.questions[0], type: "MULTI_CHOICE" }] }} onSubmit={submit} />);
    fireEvent.click(screen.getByRole("checkbox", {name:"Alpha"}));
    fireEvent.click(screen.getByRole("checkbox", {name:"Beta"}));
    fireEvent.click(screen.getByRole("checkbox", {name:"Alpha"}));
    fireEvent.click(screen.getByRole("checkbox", {name:"Alpha"}));
    click("Submit assessment");
    expect(submit).toHaveBeenCalledWith([{questionId:11,selectedOptionIds:[22,21]}]);
});
