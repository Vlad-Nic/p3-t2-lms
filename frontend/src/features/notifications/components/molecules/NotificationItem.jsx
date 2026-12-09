export default function NotificationItem({ notification, onMarkRead, isMarkingRead = false }) {
  return (
    <li
      className={`m6-notifications__item ${
        notification.read ? '' : 'm6-notifications__item--unread'
      }`}
    >
      <div className="m6-notifications__content">
        <p className="m6-notifications__title">
          {notification.title}
        </p>

        <span className="m6-notifications__state">
          {notification.read ? 'Read' : 'Unread'}
        </span>
      </div>

      {!notification.read && (
        <button
          className="m6-notifications__mark-read"
          type="button"
          aria-label={`Mark ${notification.title} as read`}
          disabled={!onMarkRead || isMarkingRead}
          aria-busy={isMarkingRead}
          onClick={() => onMarkRead(notification.id)}
        >
          {isMarkingRead ? 'Saving...' : 'Mark as read'}
        </button>
      )}
    </li>
  );
}
