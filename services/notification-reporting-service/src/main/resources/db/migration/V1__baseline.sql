CREATE TABLE notifications (
    id              CHAR(36)      NOT NULL,
    recipient_id    CHAR(36)      NOT NULL,
    type            VARCHAR(40)   NOT NULL,
    title           VARCHAR(200)  NOT NULL,
    body            VARCHAR(2000) NULL,
    is_read         BOOLEAN       NOT NULL DEFAULT FALSE,
    read_at         DATETIME(6)   NULL,
    source_event_id VARCHAR(100)  NOT NULL,
    created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(100)  NOT NULL DEFAULT 'system',
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_notifications PRIMARY KEY (id),
    CONSTRAINT uk_notifications_source_event UNIQUE (source_event_id),
    CONSTRAINT ck_notifications_type CHECK (type IN (
        'ENROLLMENT_CONFIRMED', 'ENROLLMENT_REJECTED', 'ASSESSMENT_GRADED', 'COURSE_ARCHIVED', 'REVIEW_POSTED'))
);

CREATE INDEX idx_notifications_recipient_created ON notifications (recipient_id, created_at);

CREATE TABLE processed_events (
    id           CHAR(36)     NOT NULL,
    event_id     VARCHAR(100) NOT NULL,
    consumer     VARCHAR(100) NOT NULL,
    processed_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by   VARCHAR(100) NOT NULL DEFAULT 'system',
    version      BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_processed_events PRIMARY KEY (id),
    CONSTRAINT uk_processed_events_event_consumer UNIQUE (event_id, consumer)
);

CREATE TABLE report_snapshots (
    id          CHAR(36)     NOT NULL,
    metric      VARCHAR(100) NOT NULL,
    value       JSON         NOT NULL,
    captured_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by  VARCHAR(100) NOT NULL DEFAULT 'system',
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_report_snapshots PRIMARY KEY (id)
);

CREATE INDEX idx_report_snapshots_metric_captured ON report_snapshots (metric, captured_at);
