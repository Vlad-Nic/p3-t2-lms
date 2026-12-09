import MetricCard from "../molecules/MetricCard.jsx";
import "../../pages/AdminDashboardPage.css";

export default function LearnerCompletionSummary({
    summary,
    isLoading = false,
    error = null,
}) {
    const { totalEnrolments, totalCompletions } = summary ?? {};
    const validCounts =
        [totalEnrolments, totalCompletions].every(
            (count) => Number.isSafeInteger(count) && count >= 0
        ) && totalCompletions <= totalEnrolments;

    let content;
    if (isLoading) {
        content = (
            <p className="m6-reporting__message" role="status">
                Loading your completion summary...
            </p>
        );
    } else if (error || !validCounts) {
        content = (
            <p className="m6-reporting__message m6-reporting__message--error" role="alert">
                Your completion summary is unavailable.
            </p>
        );
    } else {
        const completionRate = totalEnrolments === 0
            ? 0
            : Math.round((totalCompletions / totalEnrolments) * 100);

        content = (
            <>
                {totalEnrolments === 0 && (
                    <p role="status">You haven't enrolled in any courses yet.</p>
                )}

                <div
                    className="m6-reporting__metrics"
                    style={{ gridTemplateColumns: "repeat(auto-fit, minmax(min(100%, 13rem), 1fr))" }}
                >
                    <MetricCard label="Enrolled courses" value={totalEnrolments} />
                    <MetricCard label="Completed courses" value={totalCompletions} />
                    <MetricCard label="Completion rate" value={`${completionRate}%`} />
                </div>
            </>
        );
    }

    return (
        <section className="m6-reporting">
            <header className="m6-reporting__header">
                <h2>My completion summary</h2>
            </header>
            {content}
        </section>
    );
}
