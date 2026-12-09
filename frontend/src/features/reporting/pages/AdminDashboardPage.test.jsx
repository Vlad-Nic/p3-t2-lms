import { render, screen, within } from '@testing-library/react';
import AdminDashboardPage from './AdminDashboardPage.jsx';

describe('AdminDashboardPage', () => {
  it('shows the four summary counts under their matching labels', () => {
    // Arrange: provide sample dashboard totals.
    const summary = {
      totalUsers: 120,
      totalCourses: 18,
      totalEnrolments: 240,
      totalCompletions: 86,
    };

    // Act: display the dashboard.
    render(<AdminDashboardPage summary={summary} />);

    // Assert: the dashboard heading is visible.
    expect(
      screen.getByRole('heading', {
        name: 'Admin dashboard',
      }),
    ).toBeVisible();

    const expectedMetrics = [
      ['Users', '120'],
      ['Courses', '18'],
      ['Enrollments', '240'],
      ['Completions', '86'],
    ];

    // Each number must appear inside its own named card.
    for (const [label, value] of expectedMetrics) {
      const card = screen.getByRole('region', {
        name: label,
      });

      expect(
        within(card).getByText(value, { exact: true }),
      ).toBeVisible();
    }
  });
});
