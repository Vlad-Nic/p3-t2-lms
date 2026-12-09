import { render, screen, fireEvent } from "@testing-library/react";
import TrainerResults from "../components/organisms/TrainerResults.jsx";
import { assessmentService } from "../services/assessmentService.js";
jest.mock("../services/assessmentService.js", () => ({ assessmentService: { getAssessmentResults: jest.fn(), getResultDetails: jest.fn() } }));
const detail = { assessment: { id: 1, status: "CLOSED", passingPercentage: 70 }, questions: [] };
const attempt = { id: 5, learnerId: 7, learnerName: "Alex Morgan", assessmentId: 1, score: 8, maxScore: 10, percentage: 80, passed: true, submittedAt: "2026-12-01T10:00:00Z" };
const click = name => fireEvent.click(screen.getByRole("button", { name }));
beforeEach(() => { jest.resetAllMocks(); assessmentService.getAssessmentResults.mockResolvedValue([attempt]); assessmentService.getResultDetails.mockResolvedValue({ attempt, answers: [] }); });
test("loads results only on demand and opens an attempt", async () => {
    render(<TrainerResults detail={detail} />); expect(assessmentService.getAssessmentResults).not.toHaveBeenCalled(); click("View learner results"); await screen.findByText("Alex Morgan"); expect(assessmentService.getAssessmentResults).toHaveBeenCalledWith(1); click("View result"); await screen.findByText("LEARNER SCORE"); expect(assessmentService.getResultDetails).toHaveBeenCalledWith(5); expect(screen.queryByRole("button", { name: "Retake assessment" })).not.toBeInTheDocument(); expect(screen.queryByRole("button", { name: "Hide learner results" })).not.toBeInTheDocument();
    const back = screen.getByRole("button", { name: "Back to results" });
    expect(back.closest(".m4-results-toolbar")).not.toBeNull();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
    click("Back to results"); expect(screen.getByText("Alex Morgan")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Back to results" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Hide learner results" })).toBeEnabled();
    expect(screen.getByRole("button", { name: "View result" })).toHaveClass("m4-attempt-action");
    expect(assessmentService.getAssessmentResults).toHaveBeenCalledTimes(1); click("Hide learner results"); expect(screen.queryByText("Alex Morgan")).not.toBeInTheDocument();
});
test("renders empty results", async () => { assessmentService.getAssessmentResults.mockResolvedValueOnce([]); render(<TrainerResults detail={detail} />); click("View learner results"); expect(await screen.findByText("No attempts submitted yet.")).toBeInTheDocument(); });
test("recovers from list failure", async () => { assessmentService.getAssessmentResults.mockRejectedValueOnce(null); render(<TrainerResults detail={detail} />); click("View learner results"); expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load assessment results."); click("Retry results"); await screen.findByText("Alex Morgan"); });
test("recovers from result detail failure", async () => { assessmentService.getResultDetails.mockRejectedValueOnce(null); render(<TrainerResults detail={detail} />); click("View learner results"); await screen.findByText("Alex Morgan"); click("View result"); expect(await screen.findByRole("alert")).toHaveTextContent("Unable to load result details."); click("View result"); await screen.findByText("LEARNER SCORE"); });
test("disables result retrieval during parent operations", () => { render(<TrainerResults detail={detail} busy />); expect(screen.getByRole("button", { name: "View learner results" })).toBeDisabled(); });

test("falls back to learner ID when name is unavailable", async () => { assessmentService.getAssessmentResults.mockResolvedValueOnce([{ ...attempt, learnerName: null }]); render(<TrainerResults detail={detail} />); click("View learner results"); expect(await screen.findByText("Learner #7")).toBeInTheDocument(); });
