import { render, screen } from '@testing-library/react';
import AdminDashboardPage from './AdminDashboardPage.jsx';

const summary = {
  totalNotifications: 120,
  unreadNotifications: 34,
  notificationsByType: { ENROLLMENT_CONFIRMED: 120 },
};

function expectNoMetricCards() {
  for (const label of ['Notifications sent', 'Unread', 'Read', 'Enrollment confirmed']) {
    expect(screen.queryByRole('region', { name: label })).not.toBeInTheDocument();
  }
}

describe('Admin dashboard feedback', () => {
  it('shows a loading message while refreshing the metrics', () => {
    render(<AdminDashboardPage summary={summary} isLoading />);

    expect(screen.getByRole('status')).toHaveTextContent('Loading dashboard metrics...');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expectNoMetricCards();
  });

  it('shows an unavailable message when the report request fails', () => {
    render(<AdminDashboardPage summary={summary} error={new Error('Report request failed')} />);

    expect(screen.getByRole('alert')).toHaveTextContent('Dashboard metrics are unavailable.');
    expectNoMetricCards();
  });

  it.each([
    ['the old P2 totals', { totalUsers: 120, totalCourses: 18, totalEnrolments: 240, totalCompletions: 86 }],
    ['a missing type breakdown', { totalNotifications: 3, unreadNotifications: 1 }],
    ['a negative count', { ...summary, unreadNotifications: -1 }],
    ['a text count', { ...summary, totalNotifications: '120' }],
    ['more unread than sent', { ...summary, unreadNotifications: 121 }],
    ['a text count in the breakdown', { ...summary, notificationsByType: { REVIEW_POSTED: '4' } }],
  ])('shows an unavailable message for %s', (_name, invalidSummary) => {
    render(<AdminDashboardPage summary={invalidSummary} />);

    expect(screen.getByRole('alert')).toHaveTextContent('Dashboard metrics are unavailable.');
    expectNoMetricCards();
  });
});
