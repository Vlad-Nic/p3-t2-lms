import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import NotificationPanel from './NotificationPanel.jsx';
import NotificationCenter from './NotificationCenter.jsx';

describe('Notification states', () => {
  it('closes the list when the bell is clicked again', async () => {
    const user = userEvent.setup();

    render(
      <NotificationPanel
        notifications={[
          { id: 1, title: 'Enrollment confirmed', read: false },
        ]}
      />,
    );

    const bell = screen.getByRole('button', {
      name: 'Notifications, 1 unread',
    });

    await user.click(bell);
    expect(
      screen.getByRole('list', { name: 'Notifications' }),
    ).toBeVisible();

    await user.click(bell);
    expect(
      screen.queryByRole('list', { name: 'Notifications' }),
    ).not.toBeInTheDocument();

    expect(bell).toHaveAttribute('aria-expanded', 'false');
  });

  it('shows zero unread while keeping already-read notifications visible', async () => {
    const user = userEvent.setup();

    render(
      <NotificationPanel
        notifications={[
          { id: 1, title: 'Course published', read: true },
        ]}
      />,
    );

    const bell = screen.getByRole('button', {
      name: 'Notifications, 0 unread',
    });

    expect(bell).toHaveTextContent('0');
    await user.click(bell);

    expect(screen.getByText('Course published')).toBeVisible();
    expect(
      screen.queryByRole('button', {
        name: /^Mark .* as read$/,
      }),
    ).not.toBeInTheDocument();
  });

  // Check the empty state through both public components.
  it.each([
    ['panel', NotificationPanel],
    ['center', NotificationCenter],
  ])('shows an empty-state message in the %s', async (_name, Component) => {
    const user = userEvent.setup();
    render(<Component />);

    await user.click(
      screen.getByRole('button', {
        name: 'Notifications, 0 unread',
      }),
    );

    expect(screen.getByText('No notifications yet.')).toBeVisible();
  });
});
