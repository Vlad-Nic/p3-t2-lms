import { render, screen, within } from '@testing-library/react';
import AdminDashboardPage from './AdminDashboardPage.jsx';

const summary = {
  totalNotifications: 120,
  unreadNotifications: 34,
  notificationsByType: {
    ENROLLMENT_CONFIRMED: 52,
    ENROLLMENT_REJECTED: 6,
    ASSESSMENT_GRADED: 41,
    COURSE_ARCHIVED: 3,
    REVIEW_POSTED: 18,
  },
};

function expectCard(label, value) {
  const card = screen.getByRole('region', { name: label });
  expect(within(card).getByText(value, { exact: true })).toBeVisible();
}

describe('AdminDashboardPage', () => {
  it('shows the notification totals from the report summary', () => {
    render(<AdminDashboardPage summary={summary} />);

    expect(screen.getByRole('heading', { name: 'Admin dashboard' })).toBeVisible();
    expectCard('Notifications sent', '120');
    expectCard('Unread', '34');
    expectCard('Read', '86');
  });

  it('shows a card for every notification type', () => {
    render(<AdminDashboardPage summary={summary} />);

    expect(screen.getByRole('heading', { name: 'By notification type' })).toBeVisible();
    expectCard('Enrollment confirmed', '52');
    expectCard('Enrollment rejected', '6');
    expectCard('Assessment graded', '41');
    expectCard('Course archived', '3');
    expectCard('New review on my course', '18');
  });

  it('shows zero for a type the report does not mention', () => {
    render(
      <AdminDashboardPage
        summary={{ totalNotifications: 2, unreadNotifications: 1, notificationsByType: { ASSESSMENT_GRADED: 2 } }}
      />,
    );

    expectCard('Assessment graded', '2');
    expectCard('Course archived', '0');
  });
});
