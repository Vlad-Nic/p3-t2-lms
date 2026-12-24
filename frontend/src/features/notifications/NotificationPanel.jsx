import { useId, useState } from 'react';
import NotificationBell from './components/atoms/NotificationBell.jsx';
import NotificationItem from './components/molecules/NotificationItem.jsx';
import './NotificationPanel.css';

export default function NotificationPanel({
  notifications = [],
  unreadCount: totalUnread = null,
  onMarkRead,
  onOpen,
  pendingReadIds,
  isLoading = false,
  error = null,
}) {
  const [isOpen, setIsOpen] = useState(false);
  const panelId = useId();

  function handleToggle() {
    if (!isOpen) onOpen?.();
    setIsOpen(!isOpen);
  }

  // Derive the count from the notification data.
  const unreadCount = totalUnread ?? notifications.filter(
    (notification) => !notification.read,
  ).length;

  return (
    <div className="m6-notifications">
      <NotificationBell
        unreadCount={unreadCount}
        isOpen={isOpen}
        panelId={panelId}
        onToggle={handleToggle}
      />

      {isOpen && (
        <div
          className="m6-notifications__dropdown"
          id={panelId}
          role="region"
          aria-label="Notifications"
        >
          <header className="m6-notifications__header">
            <h2>Notifications</h2>
            <span>{unreadCount} unread</span>
          </header>

          {error && (
            <p className="m6-notifications__empty" role="alert">{error}</p>
          )}
          {notifications.length === 0 && !error && (
            <p className="m6-notifications__empty" role="status">
              {isLoading ? 'Loading notifications...' : 'No notifications yet.'}
            </p>
          )}
          {notifications.length > 0 && (
            <ul
              className="m6-notifications__list"
              aria-label="Notifications"
            >
              {notifications.map((notification) => (
                <NotificationItem
                  key={notification.id}
                  notification={notification}
                  onMarkRead={onMarkRead}
                  isMarkingRead={pendingReadIds?.has(notification.id)}
                />
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}
