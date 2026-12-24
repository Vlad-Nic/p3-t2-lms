import './AdminDashboardPage.css';
import MetricCard from '../components/molecules/MetricCard.jsx';
import { NOTIFICATION_TYPES } from '../../notifications/notificationTypes.js';

function isCount(value) {
  return Number.isSafeInteger(value) && value >= 0;
}

function isValidSummary(summary) {
  if (!summary || !isCount(summary.totalNotifications) || !isCount(summary.unreadNotifications)) {
    return false;
  }
  if (summary.unreadNotifications > summary.totalNotifications) {
    return false;
  }
  const byType = summary.notificationsByType;
  return Boolean(byType) && typeof byType === 'object'
    && Object.values(byType).every(isCount);
}

function platformTotal(value) {
  return isCount(value) ? value : 'Unavailable';
}

export default function AdminDashboardPage({
  summary,
  isLoading = false,
  error = null,
}) {
  const hasValidSummary = isValidSummary(summary);

  return (
    <section
      className="m6-reporting"
      aria-label="Admin dashboard"
    >
      <header className="m6-reporting__header">
        <h2>Admin dashboard</h2>
        <p>Platform totals and the notifications the LMS has sent.</p>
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
        <>
          <h3 className="m6-reporting__subheading m6-reporting__subheading--first">Platform</h3>
          <div className="m6-reporting__metrics m6-reporting__metrics--platform">
            <MetricCard label="Users" value={platformTotal(summary.totalUsers)} />
            <MetricCard label="Courses" value={platformTotal(summary.totalCourses)} />
          </div>

          <h3 className="m6-reporting__subheading">Notifications</h3>
          <div className="m6-reporting__metrics">
            <MetricCard label="Notifications sent" value={summary.totalNotifications} />
            <MetricCard label="Unread" value={summary.unreadNotifications} />
            <MetricCard
              label="Read"
              value={summary.totalNotifications - summary.unreadNotifications}
            />
          </div>

          <h3 className="m6-reporting__subheading">By notification type</h3>
          <div className="m6-reporting__metrics m6-reporting__metrics--types">
            {NOTIFICATION_TYPES.map(({ type, label }) => (
              <MetricCard
                key={type}
                label={label}
                value={summary.notificationsByType[type] ?? 0}
              />
            ))}
          </div>
        </>
      )}
    </section>
  );
}
