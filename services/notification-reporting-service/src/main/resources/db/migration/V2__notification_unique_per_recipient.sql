ALTER TABLE notifications
    DROP INDEX uk_notifications_source_event,
    ADD CONSTRAINT uk_notifications_event_recipient UNIQUE (source_event_id, recipient_id);
