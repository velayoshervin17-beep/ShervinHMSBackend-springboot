-- Why an open admission request was cancelled. Requests cancelled before this stay without a reason.
ALTER TABLE admission_requests ADD COLUMN cancel_reason VARCHAR(500);

-- A new account starts with this role, which has no permissions, until a role is chosen under Employees.
INSERT INTO roles (name, description)
VALUES ('NO_ROLE', 'New account, role not chosen yet')
ON CONFLICT (name) DO NOTHING;
