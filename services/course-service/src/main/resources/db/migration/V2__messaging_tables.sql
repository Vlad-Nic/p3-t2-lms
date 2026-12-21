-- =====================================================================
-- course-service V2: transactional outbox and processed_events tables
-- Matches ADR 0001 and M4's MSG-001 messaging persistence contract.
-- =====================================================================

CREATE TABLE outbox (
    id              CHAR(36)     NOT NULL,
    aggregate_type  VARCHAR(100) NOT NULL,
    aggregate_id    CHAR(36)     NOT NULL,
    event_type      VARCHAR(100) NOT NULL,
    topic           VARCHAR(249) NOT NULL,
    message_key     CHAR(36)     NOT NULL,
    payload         JSON         NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'NEW',
    retry_count     INT          NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    published_at    DATETIME(6)  NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(100) NOT NULL DEFAULT 'system',
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_outbox PRIMARY KEY (id),
    CONSTRAINT ck_outbox_status CHECK (status IN ('NEW', 'SENT', 'FAILED')),
    CONSTRAINT ck_outbox_retry_count CHECK (retry_count >= 0),
    CONSTRAINT ck_outbox_payload CHECK (JSON_TYPE(payload) = 'OBJECT')
);

CREATE INDEX idx_outbox_pending ON outbox (status, next_attempt_at, created_at);

CREATE TABLE processed_events (
    id              CHAR(36)     NOT NULL,
    event_id        CHAR(36)     NOT NULL,
    event_type      VARCHAR(100) NOT NULL,
    consumer_name   VARCHAR(100) NOT NULL,
    processed_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(100) NOT NULL DEFAULT 'system',
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_processed_events PRIMARY KEY (id),
    CONSTRAINT uk_processed_events_consumer_event UNIQUE (consumer_name, event_id)
);

CREATE INDEX idx_processed_events_processed_at ON processed_events (processed_at);
