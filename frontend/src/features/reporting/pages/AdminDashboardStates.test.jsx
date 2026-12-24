import { render, screen, within } from '@testing-library/react';
import AdminDashboardPage from './AdminDashboardPage.jsx';

const totalLabels = ['Notifications sent', 'Unread', 'Read'];

describe('Admin dashboard states', () => {
  it('displays zero counts when nothing has been sent', () => {
    render(
      <AdminDashboardPage
        summary={{ totalNotifications: 0, unreadNotifications: 0, notificationsByType: {} }}
      />,
    );

    for (const label of totalLabels) {
      const card = screen.getByRole('region', { name: label });
      expect(within(card).getByText('0')).toBeVisible();
    }
  });

  it.each([
    ['missing', undefined],
    ['null', null],
  ])('shows an unavailable message for %s summary data', (_name, summary) => {
    render(<AdminDashboardPage summary={summary} />);

    expect(screen.getByRole('alert')).toHaveTextContent('Dashboard metrics are unavailable.');
    for (const label of totalLabels) {
      expect(screen.queryByRole('region', { name: label })).not.toBeInTheDocument();
    }
  });
});
