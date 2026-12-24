import { act, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { apiClient } from '../../services/apiClient.js';
import NotificationCenter from './NotificationCenter.jsx';

afterEach(() => jest.restoreAllMocks());

function mockGet() {
  const list = jest.fn();
  const unread = jest.fn().mockRejectedValue(new Error('No unread count'));
  const get = jest.spyOn(apiClient, 'get').mockImplementation((path) =>
    path === '/notifications/unread-count' ? unread() : list(path));
  return { get, list, unread };
}

function page(...content) {
  return { content, page: 0, size: 20, totalElements: content.length, totalPages: 1 };
}

it('decreases the unread count after marking a notification as read', async () => {
  const user = userEvent.setup();
  const get = mockGet().list.mockResolvedValue(page());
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
  mockGet().list
    .mockResolvedValueOnce(page())
    .mockRejectedValueOnce(new Error('List request failed'))
    .mockResolvedValueOnce(page(notice));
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
  mockGet().list
    .mockReturnValueOnce(initial.promise)
    .mockReturnValueOnce(refresh.promise);
  render(<NotificationCenter loadFromApi />);

  await user.click(bell());
  await act(async () => refresh.resolve(page(courseNotice)));
  expect(screen.getByText(courseNotice.title)).toBeVisible();

  await act(async () => initial.resolve(page(notice)));
  expect(screen.getByText(courseNotice.title)).toBeVisible();
  expect(screen.queryByText(notice.title)).not.toBeInTheDocument();
});

it('blocks duplicate read requests and lets the user retry a failed save', async () => {
  const user = userEvent.setup();
  const save = deferredRequest();
  mockGet().list.mockResolvedValue(page(notice));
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
  const get = mockGet().list.mockResolvedValue(page(notice));
  jest.spyOn(apiClient, 'patch').mockReturnValue(save.promise);
  render(<NotificationCenter loadFromApi />);

  await user.click(bell());
  await user.click(await findReadButton());
  await user.click(bell());
  get.mockReturnValueOnce(refresh.promise);
  await user.click(bell());
  expect(await findReadButton()).toBeDisabled();

  if (refreshFirst) {
    await act(async () => refresh.resolve(page(notice, courseNotice)));
    expect(await findReadButton()).toBeDisabled();
    await act(async () => save.resolve(null));
  } else {
    await act(async () => save.resolve(null));
    await act(async () => refresh.resolve(page(notice, courseNotice)));
  }

  const panel = within(screen.getByRole('region', { name: 'Notifications' }));
  expect(panel.getByText(courseNotice.title)).toBeVisible();
  expect(panel.getByText('0 unread')).toBeVisible();
  expect(panel.queryByRole('button', { name: 'Mark Enrollment confirmed as read' })).not.toBeInTheDocument();
});

it('loads the first page of notifications from M6 and shows the message body', async () => {
  const user = userEvent.setup();
  const get = mockGet().list.mockResolvedValue(page({
    id: 'a3c1e0f2-5b6d-4e7f-8a9b-0c1d2e3f4a5b',
    type: 'ASSESSMENT_GRADED',
    title: 'Assessment result available',
    body: 'Your Java Basics quiz was graded: 85%.',
    read: false,
    createdAt: '2026-12-21T10:05:00Z',
  }));
  render(<NotificationCenter loadFromApi />);

  await user.click(bell());

  expect(get).toHaveBeenCalledWith('/notifications?page=0&size=20');
  expect(await screen.findByText('Your Java Basics quiz was graded: 85%.')).toBeVisible();
  expect(screen.getByRole('button', { name: 'Notifications, 1 unread' })).toBeVisible();
});

it('marks a notification read with its UUID', async () => {
  const user = userEvent.setup();
  const id = 'a3c1e0f2-5b6d-4e7f-8a9b-0c1d2e3f4a5b';
  mockGet().list.mockResolvedValue(page({ id, title: 'Enrollment confirmed', read: false }));
  const patch = jest.spyOn(apiClient, 'patch').mockResolvedValue({ id, read: true });
  render(<NotificationCenter loadFromApi />);

  await user.click(bell());
  await user.click(await findReadButton());

  expect(patch).toHaveBeenCalledWith(`/notifications/${id}/read`);
  expect(screen.getByText('0 unread')).toBeVisible();
});

it('shows an error instead of an empty list when the response is not a page', async () => {
  const user = userEvent.setup();
  mockGet().list.mockResolvedValue([notice]);
  render(<NotificationCenter loadFromApi />);

  await user.click(bell());

  expect(await screen.findByRole('alert')).toHaveTextContent('Could not load notifications');
});

describe('unread count from the server', () => {
  it('shows the total unread count even when only the first page is loaded', async () => {
    const user = userEvent.setup();
    const { list, unread } = mockGet();
    list.mockResolvedValue(page(notice, courseNotice));
    unread.mockResolvedValue({ unread: 27 });
    render(<NotificationCenter loadFromApi />);

    expect(await screen.findByRole('button', { name: 'Notifications, 27 unread' })).toHaveTextContent('27');
    await user.click(bell());
    expect(screen.getByText('27 unread')).toBeVisible();
  });

  it('lowers the total by one after marking a notification read', async () => {
    const user = userEvent.setup();
    const { list, unread } = mockGet();
    list.mockResolvedValue(page(notice));
    unread.mockResolvedValue({ unread: 27 });
    jest.spyOn(apiClient, 'patch').mockResolvedValue(null);
    render(<NotificationCenter loadFromApi />);

    await screen.findByRole('button', { name: 'Notifications, 27 unread' });
    await user.click(bell());
    await user.click(await findReadButton());

    expect(screen.getByRole('button', { name: 'Notifications, 26 unread' })).toBeVisible();
  });

  it('does not count a notification twice when a refresh started before it was marked read', async () => {
    const user = userEvent.setup();
    const save = deferredRequest();
    const refreshList = deferredRequest();
    const refreshCount = deferredRequest();
    const { list, unread } = mockGet();
    list.mockResolvedValue(page(notice));
    unread.mockResolvedValue({ unread: 5 });
    jest.spyOn(apiClient, 'patch').mockReturnValue(save.promise);
    render(<NotificationCenter loadFromApi />);

    await screen.findByRole('button', { name: 'Notifications, 5 unread' });
    await user.click(bell());
    await user.click(await findReadButton());
    await user.click(bell());
    list.mockReturnValueOnce(refreshList.promise);
    unread.mockReturnValueOnce(refreshCount.promise);
    await user.click(bell());

    await act(async () => save.resolve(null));
    expect(screen.getByRole('button', { name: 'Notifications, 4 unread' })).toBeVisible();

    await act(async () => {
      refreshList.resolve(page(notice));
      refreshCount.resolve({ unread: 5 });
    });
    expect(screen.getByRole('button', { name: 'Notifications, 4 unread' })).toBeVisible();
  });

  it('falls back to counting the loaded page when the count request fails', async () => {
    const { list } = mockGet();
    list.mockResolvedValue(page(notice, courseNotice));
    render(<NotificationCenter loadFromApi />);

    expect(await screen.findByRole('button', { name: 'Notifications, 1 unread' })).toBeVisible();
  });

  it('ignores a malformed count', async () => {
    const { list, unread } = mockGet();
    list.mockResolvedValue(page(notice));
    unread.mockResolvedValue({ unread: -3 });
    render(<NotificationCenter loadFromApi />);

    expect(await screen.findByRole('button', { name: 'Notifications, 1 unread' })).toBeVisible();
  });
});
