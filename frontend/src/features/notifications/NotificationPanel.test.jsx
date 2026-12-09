import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import NotificationPanel from './NotificationPanel.jsx';

// Two unread notifications and one already read.
const notifications = [
  { id: 1, title: 'Enrollment confirmed', read: false },
  { id: 2, title: 'Assessment result available', read: false },
  { id: 3, title: 'Course published', read: true },
];

describe('NotificationPanel', () => {
  it('shows the unread notification count on the bell', () => {
    render(<NotificationPanel notifications={notifications} />);

    const bell = screen.getByRole('button', {
      name: 'Notifications, 2 unread',
    });

    expect(bell).toHaveTextContent('2');
  });

  it('opens the notification list when the bell is clicked', async () => {
    const user = userEvent.setup();
    render(<NotificationPanel notifications={notifications} />);

    expect(
      screen.queryByRole('list', { name: 'Notifications' }),
    ).not.toBeInTheDocument();

    await user.click(
      screen.getByRole('button', {
        name: 'Notifications, 2 unread',
      }),
    );

    const list = screen.getByRole('list', {
      name: 'Notifications',
    });

    for (const notification of notifications) {
      expect(within(list).getByText(notification.title)).toBeVisible();
    }
  });

  it('requests marking the selected notification as read', async () => {
    const user = userEvent.setup();
    const onMarkRead = jest.fn();

    render(
      <NotificationPanel
        notifications={notifications}
        onMarkRead={onMarkRead}
      />,
    );

    await user.click(
      screen.getByRole('button', {
        name: 'Notifications, 2 unread',
      }),
    );

    await user.click(
      screen.getByRole('button', {
        name: 'Mark Enrollment confirmed as read',
      }),
    );

    expect(onMarkRead).toHaveBeenCalledTimes(1);
    expect(onMarkRead).toHaveBeenCalledWith(1);
  });
});
