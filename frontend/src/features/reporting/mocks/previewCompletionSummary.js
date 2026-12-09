const demoSummary = { totalEnrolments: 8, totalCompletions: 6 };
const emptySummary = { totalEnrolments: 0, totalCompletions: 0 };

export function getPreviewCompletionSummary(learnerId) {
    // The mock identity service assigns ID 7 to learner1@lms.dev.
    return learnerId === 7 ? demoSummary : emptySummary;
}
