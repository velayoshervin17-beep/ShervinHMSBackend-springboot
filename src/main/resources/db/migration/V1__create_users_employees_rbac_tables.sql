-- Users, employees, and RBAC schema
-- Naming rule for person records:
-- first_name (required), last_name (required), middle_name (optional), middle_initial (optional), suffix (optional)
-- Do not use a single ambiguous "name" field as source of truth.
-- Audit rule: created_at, created_by, updated_at, modified_by on all business tables.

CREATE TABLE employees (
    id                  BIGSERIAL PRIMARY KEY,
    employee_no         VARCHAR(50) UNIQUE,
    first_name          VARCHAR(100) NOT NULL,
    last_name           VARCHAR(100) NOT NULL,
    middle_name         VARCHAR(100),
    middle_initial      VARCHAR(10),
    suffix              VARCHAR(30),
    email               VARCHAR(150) UNIQUE,
    phone               VARCHAR(30),
    position_title      VARCHAR(100),
    department          VARCHAR(100),
    hired_at            DATE,
    employment_status   VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by          BIGINT,
    updated_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by         BIGINT,
    CONSTRAINT chk_employees_name_not_blank CHECK (
        LENGTH(BTRIM(first_name)) > 0 AND LENGTH(BTRIM(last_name)) > 0
    )
);

CREATE TABLE roles (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(100) NOT NULL UNIQUE,
    description     VARCHAR(255),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      BIGINT,
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by     BIGINT
);

CREATE TABLE users (
    id              BIGSERIAL PRIMARY KEY,
    employee_id     BIGINT UNIQUE REFERENCES employees(id) ON DELETE SET NULL,
    email           VARCHAR(150) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    role_id         BIGINT REFERENCES roles(id) ON DELETE SET NULL,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at   TIMESTAMP,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      BIGINT,
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by     BIGINT
);

CREATE TABLE role_permissions (
    id              BIGSERIAL PRIMARY KEY,
    role_id         BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    module          VARCHAR(100) NOT NULL,
    enabled         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      BIGINT,
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by     BIGINT,
    CONSTRAINT uq_role_permission_module UNIQUE (role_id, module)
);

CREATE TABLE role_permission_actions (
    id                  BIGSERIAL PRIMARY KEY,
    role_permission_id  BIGINT NOT NULL REFERENCES role_permissions(id) ON DELETE CASCADE,
    action              VARCHAR(50) NOT NULL,
    allowed             BOOLEAN NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by          BIGINT,
    updated_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by         BIGINT,
    CONSTRAINT uq_role_permission_action UNIQUE (role_permission_id, action)
);

CREATE INDEX idx_users_role_id ON users(role_id);
CREATE INDEX idx_users_employee_id ON users(employee_id);
CREATE INDEX idx_users_created_by ON users(created_by);
CREATE INDEX idx_users_modified_by ON users(modified_by);
CREATE INDEX idx_role_permissions_role_id ON role_permissions(role_id);
CREATE INDEX idx_role_permission_actions_role_permission_id ON role_permission_actions(role_permission_id);
