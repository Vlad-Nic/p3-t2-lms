import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import App from './App.jsx';
import { createMockAuthApi, MOCK_PASSWORD } from './features/identity/mocks/authMock.js';
import { saveSession, clearSession } from './features/identity/services/session.js';
import { apiClient } from './services/apiClient.js';

let notifications;

beforeEach(() => {
  clearSession();
  notifications = [];
  const get = apiClient.get;
  const responses = {
    '/enrollments': [],
    '/admin/reports/summary': { totalNotifications: 14, unreadNotifications: 4, notificationsByType: { ENROLLMENT_CONFIRMED: 9, REVIEW_POSTED: 5 } },
    '/admin/users?page=0&size=1': { items: [], page: 0, size: 1, totalItems: 23, totalPages: 23 },
    '/courses/manage?page=0&size=1': { content: [], page: 0, size: 1, totalElements: 7, totalPages: 7 },
  };
  jest.spyOn(apiClient, 'get').mockImplementation((path) => {
    if (path === '/notifications/unread-count') {
      return Promise.resolve({ unread: notifications.filter((item) => !item.read).length });
    }
    if (path === '/notifications?page=0&size=20') {
      return Promise.resolve({ content: notifications, page: 0, size: 20, totalElements: notifications.length, totalPages: 1 });
    }
    return Object.hasOwn(responses, path) ? Promise.resolve(responses[path]) : get(path);
  });
});

afterEach(() => {
  jest.restoreAllMocks();
  clearSession();
});

function renderAt(path) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App authApi={createMockAuthApi()} />
    </MemoryRouter>,
  );
}

function signIn(roles) {
  saveSession({ accessToken: 'test-token', user: { id: 99, firstName: 'Casey', roles } });
}

function expectNoDashboardMetrics() {
  expect(screen.queryByRole('heading', { name: 'Admin dashboard' })).not.toBeInTheDocument();
  for (const label of ['Users', 'Courses', 'Notifications sent', 'Unread', 'Read']) {
    expect(screen.queryByRole('region', { name: label })).not.toBeInTheDocument();
  }
}

describe('M6 integration with the routed app', () => {
  it('hides the bell and dashboard before login', () => {
    renderAt('/admin');
    expect(screen.getByRole('heading', { name: 'Log in to LMS' })).toBeVisible();
    expectNoDashboardMetrics();
    expect(screen.queryByRole('button', { name: /^Notifications,/ })).not.toBeInTheDocument();
  });

  it('refreshes the learner’s notifications when the bell opens and saves read status', async () => {
    const user = userEvent.setup();
    const markRead = jest.spyOn(apiClient, 'patch').mockResolvedValue(null);
    signIn(['LEARNER']);
    renderAt('/dashboard');

    await user.click(screen.getByRole('button', { name: /^Notifications\b/ }));
    expect(await screen.findByText('No notifications yet.')).toBeVisible();
    await user.click(screen.getByRole('button', { name: /^Notifications\b/ }));

    notifications = [{ id: 70, title: 'Enrollment confirmed', read: false }];
    await user.click(screen.getByRole('button', { name: /^Notifications\b/ }));
    await user.click(await screen.findByRole('button', { name: 'Mark Enrollment confirmed as read' }));

    expect(apiClient.get).toHaveBeenCalledWith('/notifications?page=0&size=20');
    expect(markRead).toHaveBeenCalledWith('/notifications/70/read');
    const panel = screen.getByRole('region', { name: 'Notifications' });
    expect(await within(panel).findByText('0 unread')).toBeVisible();
  });

  it('keeps a notification unread when saving read status fails', async () => {
    const user = userEvent.setup();
    notifications = [{ id: 70, title: 'Enrollment confirmed', read: false }];
    jest.spyOn(apiClient, 'patch').mockRejectedValue(new Error('Could not save read status'));
    signIn(['LEARNER']);
    renderAt('/dashboard');

    await user.click(await screen.findByRole('button', { name: 'Notifications, 1 unread' }));
    const panel = screen.getByRole('region', { name: 'Notifications' });
    await user.click(within(panel).getByRole('button', { name: 'Mark Enrollment confirmed as read' }));

    expect(await within(panel).findByRole('alert')).toHaveTextContent('Could not mark the notification as read');
    expect(screen.getByRole('button', { name: 'Notifications, 1 unread' })).toBeVisible();
  });

  it('an administrator logs in, lands on /admin and sees the notification totals', async () => {
    const user = userEvent.setup();
    renderAt('/login');

    await user.type(screen.getByLabelText('Email'), 'admin1@lms.dev');
    await user.type(screen.getByLabelText('Password'), MOCK_PASSWORD);
    await user.click(screen.getByRole('button', { name: 'Log in' }));

    expect(await screen.findByRole('heading', { name: 'Admin dashboard' })).toBeVisible();
    for (const [label, value] of [['Users', '23'], ['Courses', '7'], ['Notifications sent', '14'], ['Unread', '4'], ['Read', '10'], ['New review on my course', '5']]) {
      expect(within(await screen.findByRole('region', { name: label })).getByText(value)).toBeVisible();
    }
    expect(apiClient.get).toHaveBeenCalledWith('/admin/reports/summary');
  });

  it.each([
    ['a learner', ['LEARNER']],
    ['a trainer', ['TRAINER']],
    ['a user with no roles', []],
  ])('blocks %s from the admin dashboard (403)', (_name, roles) => {
    signIn(roles);
    renderAt('/admin');
    expect(screen.getByRole('heading', { name: '403 - Access denied' })).toBeVisible();
    expectNoDashboardMetrics();
  });
});
