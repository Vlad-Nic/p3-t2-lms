-- Keep V4 immutable. Existing sagas retain their original 30-second window.
ALTER TABLE saga_state
    ADD COLUMN deadline_at DATETIME(6) NULL,
    ADD COLUMN trace_id VARCHAR(255) NULL;

UPDATE saga_state
SET deadline_at = DATE_ADD(created_at, INTERVAL 30 SECOND),
    trace_id = REPLACE(id, '-', '');

ALTER TABLE saga_state
    MODIFY COLUMN deadline_at DATETIME(6) NOT NULL,
    MODIFY COLUMN trace_id VARCHAR(255) NOT NULL,
    DROP CHECK ck_saga_status,
    ADD CONSTRAINT ck_saga_status_v5 CHECK (status IN ('VALIDATING','COMPLETED','COMPENSATED','FAILED'));

CREATE INDEX idx_saga_status_deadline ON saga_state (status, deadline_at, id);
