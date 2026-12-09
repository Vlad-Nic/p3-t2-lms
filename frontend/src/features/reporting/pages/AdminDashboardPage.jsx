import './AdminDashboardPage.css';
import MetricCard from '../components/molecules/MetricCard.jsx';

const metricDefinitions = [
  { key: 'totalUsers', label: 'Users' },
  { key: 'totalCourses', label: 'Courses' },
  { key: 'totalEnrolments', label: 'Enrollments' },
  { key: 'totalCompletions', label: 'Completions' },
];

export default function AdminDashboardPage({
  summary,
  isLoading = false,
  error = null,
}) {
  // Require all four counts to be nonnegative whole numbers.
  const hasValidSummary =
    Boolean(summary) &&
    metricDefinitions.every(
      ({ key }) =>
        Number.isSafeInteger(summary[key]) && summary[key] >= 0,
    );

  return (
    <section
      className="m6-reporting"
      aria-label="Admin dashboard"
    >
      <header className="m6-reporting__header">
        <h2>Admin dashboard</h2>
        <p>Overview of learning and training activity.</p>
      </header>

      {isLoading ? (
        <p className="m6-reporting__message" role="status">
          Loading dashboard metrics...
        </p>
      ) : error || !hasValidSummary ? (
        <p
          className="m6-reporting__message m6-reporting__message--error"
          role="alert"
        >
          Dashboard metrics are unavailable.
        </p>
      ) : (
        <div className="m6-reporting__metrics">
          {metricDefinitions.map(({ key, label }) => (
            <MetricCard
              key={key}
              label={label}
              value={summary[key]}
            />
          ))}
        </div>
      )}
    </section>
  );
}
