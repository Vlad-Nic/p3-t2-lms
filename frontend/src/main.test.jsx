import { act } from 'react';
import ReactDOM from 'react-dom/client';
import { within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { saveSession, clearSession } from './features/identity/services/session.js';
import { apiClient } from './services/apiClient.js';

beforeEach(() => clearSession());
afterEach(() => {
  jest.restoreAllMocks();
  clearSession();
});

it('starts the real app: an admin session opens on /admin with the dashboard and bell', async () => {
  const user = userEvent.setup();
  const get = apiClient.get;
  jest.spyOn(apiClient, 'get').mockImplementation((path) => {
    if (path === '/notifications?page=0&size=20') {
      return Promise.resolve({
        content: [
          { id: 41, title: 'Enrollment confirmed', read: false },
          { id: 42, title: 'Assessment result available', read: false },
        ],
        page: 0,
        size: 20,
        totalElements: 2,
        totalPages: 1,
      });
    }
    if (path === '/notifications/unread-count') {
      return Promise.resolve({ unread: 2 });
    }
    if (path === '/admin/users?page=0&size=1') {
      return Promise.resolve({ items: [], page: 0, size: 1, totalItems: 5, totalPages: 5 });
    }
    if (path === '/courses/manage?page=0&size=1') {
      return Promise.resolve({ content: [], page: 0, size: 1, totalElements: 3, totalPages: 3 });
    }
    if (path === '/admin/reports/summary') {
      return Promise.resolve({ totalNotifications: 7, unreadNotifications: 2, notificationsByType: { ENROLLMENT_CONFIRMED: 7 } });
    }
    return get(path);
  });
  const markRead = jest.spyOn(apiClient, 'patch').mockResolvedValue(null);
  saveSession({ accessToken: 'test-token', user: { id: 1, firstName: 'Alice', roles: ['ADMIN', 'TRAINER'] } });

  const container = document.createElement('div');
  container.id = 'root';
  document.body.appendChild(container);
  const createRootSpy = jest.spyOn(ReactDOM, 'createRoot');

  try {
    // main.jsx wraps App in BrowserRouter; "/" redirects an admin to /admin.
    await act(async () => {
      require('./main.jsx');
    });
    const app = within(container);

    expect(await app.findByRole('heading', { name: 'Admin dashboard' })).toBeVisible();
    expect(window.location.pathname).toBe('/admin');
    expect(within(await app.findByRole('region', { name: 'Notifications sent' })).getByText('7')).toBeVisible();
    expect(within(app.getByRole('region', { name: 'Users' })).getByText('5')).toBeVisible();

    await user.click(await app.findByRole('button', { name: 'Notifications, 2 unread' }));
    await user.click(app.getByRole('button', { name: 'Mark Enrollment confirmed as read' }));
    expect(markRead).toHaveBeenCalledWith('/notifications/41/read');
    expect(await app.findByRole('button', { name: 'Notifications, 1 unread' })).toHaveTextContent('1');
  } finally {
    const appRoot = createRootSpy.mock.results[0]?.value;
    if (appRoot && typeof appRoot.unmount === 'function') {
      await act(async () => {
        appRoot.unmount();
      });
    }
    createRootSpy.mockRestore();
    container.remove();
  }
});
