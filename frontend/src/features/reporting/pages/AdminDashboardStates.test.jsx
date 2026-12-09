import { render, screen, within } from '@testing-library/react';
import AdminDashboardPage from './AdminDashboardPage.jsx';

const metricLabels = [
  'Users',
  'Courses',
  'Enrollments',
  'Completions',
];

describe('Admin dashboard states', () => {
  it('displays zero counts when there are no records', () => {
    render(
      <AdminDashboardPage
        summary={{
          totalUsers: 0,
          totalCourses: 0,
          totalEnrolments: 0,
          totalCompletions: 0,
        }}
      />,
    );

    for (const label of metricLabels) {
      const card = screen.getByRole('region', {
        name: label,
      });

      expect(within(card).getByText('0')).toBeVisible();
    }
  });

  it.each([
    ['missing', undefined],
    ['null', null],
  ])('shows an unavailable message for %s summary data', (_name, summary) => {
    render(<AdminDashboardPage summary={summary} />);

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Dashboard metrics are unavailable.',
    );

    // Unavailable data must not produce metric cards.
    for (const label of metricLabels) {
      expect(
        screen.queryByRole('region', {
          name: label,
        }),
      ).not.toBeInTheDocument();
    }
  });
});
