-- Employees gets its own permissions. Each role starts with what it may do in User Accounts,
-- which covered employees until now.
INSERT INTO role_permissions (role_id, module, enabled)
SELECT role_id, 'EMPLOYEES', enabled
FROM role_permissions
WHERE module = 'USER_ACCOUNTS';

INSERT INTO role_permission_actions (role_permission_id, action, allowed)
SELECT employees.id, user_account_actions.action, user_account_actions.allowed
FROM role_permissions employees
JOIN role_permissions user_accounts ON user_accounts.role_id = employees.role_id AND user_accounts.module = 'USER_ACCOUNTS'
JOIN role_permission_actions user_account_actions ON user_account_actions.role_permission_id = user_accounts.id
WHERE employees.module = 'EMPLOYEES';
