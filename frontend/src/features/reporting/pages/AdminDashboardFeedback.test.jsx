import { render, screen } from '@testing-library/react';
import AdminDashboardPage from './AdminDashboardPage.jsx';

const summary = {
  totalUsers: 120,
  totalCourses: 18,
  totalEnrolments: 240,
  totalCompletions: 86,
};

function expectNoMetricCards() {
  for (const label of ['Users', 'Courses', 'Enrollments', 'Completions']) {
    expect(
      screen.queryByRole('region', { name: label }),
    ).not.toBeInTheDocument();
  }
}

describe('Admin dashboard feedback', () => {
  it('shows a loading message while refreshing the metrics', () => {
    render(
      <AdminDashboardPage
        summary={summary}
        isLoading
      />,
    );

    expect(screen.getByRole('status')).toHaveTextContent(
      'Loading dashboard metrics...',
    );

    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expectNoMetricCards();
  });

  it('shows an unavailable message when the report request fails', () => {
    render(
      <AdminDashboardPage
        summary={summary}
        error={new Error('Report request failed')}
      />,
    );

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Dashboard metrics are unavailable.',
    );

    expectNoMetricCards();
  });

  it.each([
    [
      'incomplete totals',
      {
        totalUsers: 120,
        totalCourses: 18,
        totalEnrolments: 240,
      },
    ],
    ['a negative count', { ...summary, totalCompletions: -1 }],
    ['a text count', { ...summary, totalUsers: '120' }],
  ])('shows an unavailable message for %s', (_name, invalidSummary) => {
    render(<AdminDashboardPage summary={invalidSummary} />);

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Dashboard metrics are unavailable.',
    );

    expectNoMetricCards();
  });
});
