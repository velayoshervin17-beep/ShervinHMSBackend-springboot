-- Default permissions for the new outpatient visits module. Only VIEW, WRITE and MANAGE exist (V25).
-- A role that already has saved permissions for this module keeps them unchanged.
-- SUPER_ADMIN is not listed because it may always do everything.
WITH default_permissions (role_name, action) AS (VALUES
    ('ADMIN', 'VIEW'),
    ('ADMIN', 'WRITE'),
    ('ADMIN', 'MANAGE'),
    ('DOCTOR', 'VIEW'),
    ('DOCTOR', 'WRITE'),
    ('NURSE', 'VIEW'),
    ('NURSE', 'WRITE'),
    ('FRONT_DESK', 'VIEW'),
    ('FRONT_DESK', 'WRITE'),
    ('ADMISSION', 'VIEW'),
    ('SUPERVISOR', 'VIEW')
),
new_role_permissions AS (
    INSERT INTO role_permissions (role_id, module, enabled)
    SELECT DISTINCT roles.id, 'OUTPATIENT_VISITS', TRUE
    FROM default_permissions
    JOIN roles ON roles.name = default_permissions.role_name
    ON CONFLICT (role_id, module) DO NOTHING
    RETURNING id, role_id
)
INSERT INTO role_permission_actions (role_permission_id, action, allowed)
SELECT new_role_permissions.id, default_permissions.action, TRUE
FROM new_role_permissions
JOIN roles ON roles.id = new_role_permissions.role_id
JOIN default_permissions ON default_permissions.role_name = roles.name
ON CONFLICT (role_permission_id, action) DO NOTHING;
