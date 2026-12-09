import { render, screen } from "@testing-library/react";
import LearnerCompletionSummary from "./LearnerCompletionSummary.jsx";

const sample = { totalEnrolments: 8, totalCompletions: 6 };

it("shows zero percent and an empty message when the learner has no enrolments", () => {
    render(
        <LearnerCompletionSummary
            summary={{ totalEnrolments: 0, totalCompletions: 0 }}
        />
    );

    expect(screen.getByRole("status")).toHaveTextContent(
        "You haven't enrolled in any courses yet."
    );
    expect(screen.getByText("0%")).toBeVisible();
});

it("shows a loading message while the summary is pending", () => {
    render(<LearnerCompletionSummary summary={sample} isLoading />);

    expect(screen.getByRole("status")).toHaveTextContent("Loading your completion summary");
    expect(screen.queryByRole("region", { name: "Completion rate" })).not.toBeInTheDocument();
});

it.each([
    ["missing data", { summary: null }],
    ["inconsistent counts", { summary: { totalEnrolments: 2, totalCompletions: 3 } }],
    ["a failed request", { summary: sample, error: new Error("Request failed") }],
])("shows an unavailable message for %s", (_case, props) => {
    render(<LearnerCompletionSummary {...props} />);

    expect(screen.getByRole("alert")).toHaveTextContent("Your completion summary is unavailable.");
    expect(screen.queryByRole("region", { name: "Completion rate" })).not.toBeInTheDocument();
});
