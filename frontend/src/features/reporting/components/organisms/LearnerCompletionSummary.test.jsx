import { render, screen, within } from "@testing-library/react";
import LearnerCompletionSummary from "./LearnerCompletionSummary.jsx";

it("shows the learner's enrolments, completions, and completion rate", () => {
    render(
        <LearnerCompletionSummary
            summary={{ totalEnrolments: 8, totalCompletions: 6 }}
        />
    );

    expect(screen.getByRole("heading", { name: "My completion summary" })).toBeVisible();

    const expectedMetrics = [
        ["Enrolled courses", "8"],
        ["Completed courses", "6"],
        ["Completion rate", "75%"],
    ];

    for (const [label, value] of expectedMetrics) {
        const card = screen.getByRole("region", { name: label });
        expect(within(card).getByText(value)).toBeVisible();
    }
});
