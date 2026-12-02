-- MySQL 8.4 / InnoDB. Two new tables for the rabbitmq notification delivery mode (cgv.notification.delivery=rabbitmq).
-- Nothing existing is changed or dropped. The deploy profile (ddl-auto update) creates these tables when the application
-- starts, so this file is only for databases managed by hand. The async delivery mode does not read or write them.
--
-- notification_outbox:   events saved in the same transaction as the reservation confirmation, published to RabbitMQ afterwards.
-- notification_delivery: history of notifications already sent; the unique event_id stops a redelivered message from sending twice.
--
-- CREATE TABLE IF NOT EXISTS makes a repeat run harmless. If a table already exists with another shape, compare it with
-- SHOW CREATE TABLE before relying on it.

CREATE TABLE IF NOT EXISTS notification_outbox (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    event_id        VARCHAR(36)  NOT NULL,
    event_type      ENUM ('RESERVATION_CONFIRMED') NOT NULL,
    reservation_id  BIGINT       NOT NULL,
    payload         TEXT         NOT NULL,
    status          ENUM ('FAILED', 'PENDING', 'PUBLISHED') NOT NULL,
    attempt_count   INTEGER      NOT NULL,
    next_attempt_at DATETIME(6)  NOT NULL,
    published_at    DATETIME(6),
    last_error      VARCHAR(500),
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_notification_outbox_event_id UNIQUE (event_id),
    -- The relay reads: WHERE status = 'PENDING' AND next_attempt_at <= now ORDER BY id.
    INDEX idx_notification_outbox_status_next_attempt (status, next_attempt_at)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS notification_delivery (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    event_id       VARCHAR(36) NOT NULL,
    reservation_id BIGINT      NOT NULL,
    sent_at        DATETIME(6) NOT NULL,
    created_at     DATETIME(6) NOT NULL,
    updated_at     DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_notification_delivery_event_id UNIQUE (event_id)
) ENGINE = InnoDB;

-- Rollback (not part of the normal run). Dropping loses the unsent events and the sent history:
-- DROP TABLE notification_delivery;
-- DROP TABLE notification_outbox;
