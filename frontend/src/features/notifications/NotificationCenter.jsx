import { useCallback, useEffect, useRef, useState } from 'react';
import { getNotifications, getUnreadCount, markNotificationRead } from './services/notificationApi.js';
import NotificationPanel from './NotificationPanel.jsx';

async function loadUnreadCount() {
  try {
    return await getUnreadCount();
  } catch {
    return null;
  }
}

export default function NotificationCenter({
  initialNotifications = [],
  loadFromApi = false,
}) {
  const [notifications, setNotifications] = useState(initialNotifications);
  const [serverUnread, setServerUnread] = useState(null);
  const [isLoading, setIsLoading] = useState(loadFromApi);
  const [loadError, setLoadError] = useState(null);
  const [readError, setReadError] = useState(null);
  const [pendingReadIds, setPendingReadIds] = useState(() => new Set());
  const pendingReads = useRef(new Set());
  const locallyRead = useRef(new Set());
  const latestRequest = useRef(0);

  const loadNotifications = useCallback(async () => {
    const request = ++latestRequest.current;
    setIsLoading(true);
    setLoadError(null);

    try {
      const [received, unread] = await Promise.all([getNotifications(), loadUnreadCount()]);
      if (request === latestRequest.current) {
        const readIds = locallyRead.current;
        setNotifications(
          received.map((item) => (readIds.has(item.id) ? { ...item, read: true } : item)),
        );
        if (unread === null) {
          setServerUnread(null);
        } else {
          const staleUnread = received.filter((item) => !item.read && readIds.has(item.id)).length;
          setServerUnread(Math.max(unread - staleUnread, 0));
        }
      }
    } catch {
      if (request === latestRequest.current) {
        setLoadError('Could not load notifications. Reopen the bell to try again.');
      }
    } finally {
      if (request === latestRequest.current) {
        setIsLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    if (!loadFromApi) return undefined;
    void loadNotifications();
    return () => {
      latestRequest.current += 1;
    };
  }, [loadFromApi, loadNotifications]);

  async function handleMarkRead(notificationId) {
    if (loadFromApi) {
      const pending = pendingReads.current;
      if (pending.has(notificationId)) return;

      pending.add(notificationId);
      setPendingReadIds(new Set(pending));
      setReadError(null);
      try {
        await markNotificationRead(notificationId);
      } catch {
        setReadError('Could not mark the notification as read. Try again.');
        return;
      } finally {
        pending.delete(notificationId);
        setPendingReadIds(new Set(pending));
      }
    }

    if (locallyRead.current.has(notificationId)) return;
    locallyRead.current.add(notificationId);
    const wasUnread = notifications.some((item) => item.id === notificationId && !item.read);
    if (wasUnread) {
      setServerUnread((count) => (count === null ? null : Math.max(count - 1, 0)));
    }
    setNotifications((current) =>
      current.map((item) =>
        item.id === notificationId ? { ...item, read: true } : item,
      ),
    );
  }

  return (
    <NotificationPanel
      notifications={notifications}
      unreadCount={serverUnread}
      onMarkRead={handleMarkRead}
      onOpen={loadFromApi ? loadNotifications : undefined}
      pendingReadIds={pendingReadIds}
      isLoading={isLoading}
      error={readError || loadError}
    />
  );
}
