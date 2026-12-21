-- Extend the merged V2 constraint without editing its Flyway checksum.
ALTER TABLE outbox
    DROP CHECK ck_outbox_status,
    ADD CONSTRAINT ck_outbox_status_v3 CHECK (status IN ('NEW', 'SENT', 'FAILED'));
