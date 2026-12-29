-- Centralized in-app notifications.
-- Notifications are event-driven, DB-backed records; per-recipient read state is tracked independently.
-- No frontend route/URL columns are stored here.

CREATE TABLE notifications (
    id             BIGSERIAL PRIMARY KEY,
    type           VARCHAR(100) NOT NULL,
    title          VARCHAR(255) NOT NULL,
    message        TEXT NOT NULL,
    reference_type VARCHAR(100),
    reference_id   BIGINT,
    scope          VARCHAR(20) NOT NULL,
    created_by     BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_notifications_scope CHECK (scope IN ('USER', 'USERS', 'ROLE', 'GLOBAL'))
);

CREATE TABLE notification_recipients (
    id              BIGSERIAL PRIMARY KEY,
    notification_id BIGINT NOT NULL REFERENCES notifications(id) ON DELETE CASCADE,
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    is_read         BOOLEAN NOT NULL DEFAULT FALSE,
    read_at         TIMESTAMP,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_notification_recipient UNIQUE (notification_id, user_id)
);

CREATE INDEX idx_notifications_created_at ON notifications(created_at DESC);
CREATE INDEX idx_notifications_reference ON notifications(reference_type, reference_id);
CREATE INDEX idx_notifications_created_by ON notifications(created_by);
CREATE INDEX idx_notification_recipients_user_unread ON notification_recipients(user_id, is_read);
CREATE INDEX idx_notification_recipients_user_created_at ON notification_recipients(user_id, created_at DESC);
CREATE INDEX idx_notification_recipients_notification_id ON notification_recipients(notification_id);
