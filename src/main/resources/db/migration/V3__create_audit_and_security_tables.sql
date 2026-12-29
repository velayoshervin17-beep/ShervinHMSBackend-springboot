 -- Centralized audit/security logging tables.
-- audit_logs: user activities and record changes.
-- security_events: authentication/security lifecycle events.
-- Application logs (exceptions/debugging/performance) stay in application logs, not DB.

CREATE TABLE audit_logs (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT,
    username        VARCHAR(150),
    module          VARCHAR(100) NOT NULL,
    action          VARCHAR(100) NOT NULL,
    entity_type     VARCHAR(100),
    entity_id       BIGINT,
    description     TEXT,
    old_values      JSONB NOT NULL DEFAULT '{}'::jsonb,
    new_values      JSONB NOT NULL DEFAULT '{}'::jsonb,
    status          VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    ip_address      VARCHAR(64),
    user_agent      TEXT,
    correlation_id  VARCHAR(100),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_audit_logs_status CHECK (status IN ('SUCCESS', 'FAILED', 'DENIED'))
);

CREATE TABLE security_events (
    id              BIGSERIAL PRIMARY KEY,
    event_type      VARCHAR(80) NOT NULL,
    user_id         BIGINT,
    username        VARCHAR(150),
    attempted_email VARCHAR(150),
    status          VARCHAR(20) NOT NULL,
    reason          VARCHAR(255),
    ip_address      VARCHAR(64),
    user_agent      TEXT,
    correlation_id  VARCHAR(100),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_security_events_status CHECK (status IN ('SUCCESS', 'FAILED', 'DENIED'))
);

CREATE INDEX idx_audit_logs_created_at ON audit_logs(created_at DESC);
CREATE INDEX idx_audit_logs_user_id_created_at ON audit_logs(user_id, created_at DESC);
CREATE INDEX idx_audit_logs_module_action ON audit_logs(module, action);
CREATE INDEX idx_audit_logs_entity ON audit_logs(entity_type, entity_id);
CREATE INDEX idx_audit_logs_correlation_id ON audit_logs(correlation_id);
CREATE INDEX idx_audit_logs_status_created_at ON audit_logs(status, created_at DESC);

CREATE INDEX idx_security_events_type_created_at ON security_events(event_type, created_at DESC);
CREATE INDEX idx_security_events_username_created_at ON security_events(username, created_at DESC);
CREATE INDEX idx_security_events_correlation_id ON security_events(correlation_id);
CREATE INDEX idx_security_events_status_created_at ON security_events(status, created_at DESC);
