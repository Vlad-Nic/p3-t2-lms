import { act, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { apiClient } from '../../services/apiClient.js';
import NotificationCenter from './NotificationCenter.jsx';

afterEach(() => jest.restoreAllMocks());

it('decreases the unread count after marking a notification as read', async () => {
  const user = userEvent.setup();
  const get = jest.spyOn(apiClient, 'get').mockResolvedValue([]);
  const patch = jest.spyOn(apiClient, 'patch').mockResolvedValue(null);

  render(
    <NotificationCenter
      initialNotifications={[
        { id: 1, title: 'Enrollment confirmed', read: false },
        { id: 2, title: 'Assessment result available', read: false },
        { id: 3, title: 'Course published', read: true },
      ]}
    />,
  );

  // Open the list and mark the first notification as read.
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

  // The unread count decreases.
  expect(
    screen.getByRole('button', {
      name: 'Notifications, 1 unread',
    }),
  ).toHaveTextContent('1');

  // The notification remains visible, with its read action removed.
  expect(screen.getByText('Enrollment confirmed')).toBeVisible();

  expect(
    screen.queryByRole('button', {
      name: 'Mark Enrollment confirmed as read',
    }),
  ).not.toBeInTheDocument();
  expect(get).not.toHaveBeenCalled();
  expect(patch).not.toHaveBeenCalled();
});

const notice = { id: 1, title: 'Enrollment confirmed', read: false };
const courseNotice = { id: 2, title: 'Course published: Java Basics', read: true };

function deferredRequest() {
  let resolve;
  let reject;
  const promise = new Promise((resolveRequest, rejectRequest) => {
    resolve = resolveRequest;
    reject = rejectRequest;
  });
  return { promise, resolve, reject };
}

function bell() {
  return screen.getByRole('button', { name: /^Notifications,/ });
}

function findReadButton() {
  return screen.findByRole('button', { name: 'Mark Enrollment confirmed as read' });
}

it('retries a failed list request when the bell is reopened', async () => {
  const user = userEvent.setup();
  jest.spyOn(apiClient, 'get')
    .mockResolvedValueOnce([])
    .mockRejectedValueOnce(new Error('List request failed'))
    .mockResolvedValueOnce([notice]);
  render(<NotificationCenter loadFromApi />);

  await user.click(bell());
  expect(await screen.findByRole('alert')).toHaveTextContent('Could not load notifications');

  await user.click(bell());
  await user.click(bell());
  expect(await findReadButton()).toBeEnabled();
  expect(screen.queryByRole('alert')).not.toBeInTheDocument();
});

it('keeps the newer notification list when an older request finishes later', async () => {
  const user = userEvent.setup();
  const initial = deferredRequest();
  const refresh = deferredRequest();
  jest.spyOn(apiClient, 'get')
    .mockReturnValueOnce(initial.promise)
    .mockReturnValueOnce(refresh.promise);
  render(<NotificationCenter loadFromApi />);

  await user.click(bell());
  await act(async () => refresh.resolve([courseNotice]));
  expect(screen.getByText(courseNotice.title)).toBeVisible();

  await act(async () => initial.resolve([notice]));
  expect(screen.getByText(courseNotice.title)).toBeVisible();
  expect(screen.queryByText(notice.title)).not.toBeInTheDocument();
});

it('blocks duplicate read requests and lets the user retry a failed save', async () => {
  const user = userEvent.setup();
  const save = deferredRequest();
  jest.spyOn(apiClient, 'get').mockResolvedValue([notice]);
  const patch = jest.spyOn(apiClient, 'patch')
    .mockReturnValueOnce(save.promise)
    .mockResolvedValueOnce(null);
  render(<NotificationCenter loadFromApi />);

  await user.click(bell());
  const button = await findReadButton();
  await user.click(button);
  expect(button).toBeDisabled();
  await user.click(button);
  expect(patch).toHaveBeenCalledTimes(1);

  await act(async () => save.reject(new Error('Read request failed')));
  expect(screen.getByRole('alert')).toHaveTextContent('Could not mark the notification as read');
  expect(button).toBeEnabled();
  await user.click(button);

  expect(patch).toHaveBeenCalledTimes(2);
  expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  expect(screen.getByText('0 unread')).toBeVisible();
});

it.each([true, false])('preserves read status during a refresh (refresh finishes first: %s)', async (refreshFirst) => {
  const user = userEvent.setup();
  const save = deferredRequest();
  const refresh = deferredRequest();
  const get = jest.spyOn(apiClient, 'get').mockResolvedValue([notice]);
  jest.spyOn(apiClient, 'patch').mockReturnValue(save.promise);
  render(<NotificationCenter loadFromApi />);

  await user.click(bell());
  await user.click(await findReadButton());
  await user.click(bell());
  get.mockReturnValueOnce(refresh.promise);
  await user.click(bell());
  expect(await findReadButton()).toBeDisabled();

  if (refreshFirst) {
    await act(async () => refresh.resolve([notice, courseNotice]));
    expect(await findReadButton()).toBeDisabled();
    await act(async () => save.resolve(null));
  } else {
    await act(async () => save.resolve(null));
    await act(async () => refresh.resolve([notice, courseNotice]));
  }

  const panel = within(screen.getByRole('region', { name: 'Notifications' }));
  expect(panel.getByText(courseNotice.title)).toBeVisible();
  expect(panel.getByText('0 unread')).toBeVisible();
  expect(panel.queryByRole('button', { name: 'Mark Enrollment confirmed as read' })).not.toBeInTheDocument();
});
