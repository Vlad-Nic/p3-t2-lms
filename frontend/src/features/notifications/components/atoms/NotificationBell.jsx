export default function NotificationBell({
  unreadCount,
  isOpen,
  panelId,
  onToggle,
}) {
  return (
    <button
      className="m6-notifications__bell"
      type="button"
      aria-label={`Notifications, ${unreadCount} unread`}
      aria-expanded={isOpen}
      aria-controls={isOpen ? panelId : undefined}
      onClick={onToggle}
    >
      <svg
        width="24"
        height="24"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinecap="round"
        strokeLinejoin="round"
        aria-hidden="true"
        focusable="false"
      >
        <path d="M6 9a6 6 0 0 1 12 0v5l2 3H4l2-3V9Z" />
        <path d="M10 20h4" />
      </svg>

      <span className="m6-notifications__badge" aria-hidden="true">
        {unreadCount}
      </span>
    </button>
  );
}
