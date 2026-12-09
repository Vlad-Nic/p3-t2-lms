import { useCallback, useEffect, useRef, useState } from 'react';
import { apiClient } from '../../services/apiClient.js';
import NotificationPanel from './NotificationPanel.jsx';

export default function NotificationCenter({
  initialNotifications = [],
  loadFromApi = false,
}) {
  const [notifications, setNotifications] = useState(initialNotifications);
  const [isLoading, setIsLoading] = useState(loadFromApi);
  const [loadError, setLoadError] = useState(null);
  const [readError, setReadError] = useState(null);
  const [pendingReadIds, setPendingReadIds] = useState(() => new Set());
  const pendingReads = useRef(new Set());
  const latestRequest = useRef(0);

  const loadNotifications = useCallback(async () => {
    const request = ++latestRequest.current;
    setIsLoading(true);
    setLoadError(null);

    try {
      const received = await apiClient.get('/notifications');
      if (!Array.isArray(received)) {
        throw new Error('Expected a notification list');
      }
      if (request === latestRequest.current) {
        setNotifications((current) => {
          // A list request may have started before a successful mark-as-read.
          const readIds = new Set(current.filter((item) => item.read).map((item) => item.id));
          return received.map((item) =>
            readIds.has(item.id) ? { ...item, read: true } : item,
          );
        });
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
        await apiClient.patch(`/notifications/${encodeURIComponent(notificationId)}/read`);
      } catch {
        setReadError('Could not mark the notification as read. Try again.');
        return;
      } finally {
        pending.delete(notificationId);
        setPendingReadIds(new Set(pending));
      }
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
      onMarkRead={handleMarkRead}
      onOpen={loadFromApi ? loadNotifications : undefined}
      pendingReadIds={pendingReadIds}
      isLoading={isLoading}
      error={readError || loadError}
    />
  );
}
