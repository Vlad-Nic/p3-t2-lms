import { USE_MOCK_API } from "../config/apiConfig.js";
import { useAuth } from "../features/identity/auth/AuthContext.jsx";
import { enrollmentService } from "../features/enrollments/services/enrollmentService.js";
import LearnerCompletionSummary from "../features/reporting/components/organisms/LearnerCompletionSummary.jsx";
import { useReportSummary } from "../features/reporting/hooks/useReportSummary.js";
import { getPreviewCompletionSummary } from "../features/reporting/mocks/previewCompletionSummary.js";

async function loadCompletionSummary() {
    const enrollments = await enrollmentService.getEnrollments();
    const activeEnrollments = enrollments.filter(({ status }) =>
        status === "ACTIVE" || status === "CONFIRMED" || status === "COMPLETED",
    );
    return {
        totalEnrolments: activeEnrollments.length,
        totalCompletions: activeEnrollments.filter(({ status }) => status === "COMPLETED").length,
    };
}

export default function DashboardPage() {
    const { user } = useAuth();
    const isLearner = user.roles.includes("LEARNER");
    const report = useReportSummary(loadCompletionSummary, isLearner && !USE_MOCK_API ? user.id : null);
    const summaryProps = isLearner && USE_MOCK_API
        ? { summary: getPreviewCompletionSummary(user.id) }
        : report;

    return (
        <section>
            <h1>Welcome, {user.firstName}</h1>
            <p>Roles: {user.roles.join(", ")}</p>

            {isLearner && (
                <>
                    <LearnerCompletionSummary {...summaryProps} />
                    {USE_MOCK_API && <p>Completion summary uses sample data.</p>}
                </>
            )}
        </section>
    );
}
