-- What each role may do from the start in the front office, admission, ward and administration modules:
-- one line per role, module and action. LABS_IMAGING has no defaults until that feature is built.
-- Anything not listed is not allowed. SUPER_ADMIN is not listed because it may always do everything.
-- A role that already has saved permissions for a module keeps them unchanged.
WITH default_permissions (role_name, module, action) AS (VALUES
    -- ADMIN
    ('ADMIN', 'APPOINTMENTS', 'VIEW'),
    ('ADMIN', 'APPOINTMENTS', 'WRITE'),
    ('ADMIN', 'APPOINTMENTS', 'EDIT'),
    ('ADMIN', 'APPOINTMENTS', 'MANAGE'),
    ('ADMIN', 'ADMISSION_REQUESTS', 'VIEW'),
    ('ADMIN', 'ADMISSION_REQUESTS', 'WRITE'),
    ('ADMIN', 'ADMISSION_REQUESTS', 'EDIT'),
    ('ADMIN', 'ADMISSION_REQUESTS', 'MANAGE'),
    ('ADMIN', 'ADMISSIONS', 'VIEW'),
    ('ADMIN', 'ADMISSIONS', 'WRITE'),
    ('ADMIN', 'ADMISSIONS', 'EDIT'),
    ('ADMIN', 'ADMISSIONS', 'MANAGE'),
    ('ADMIN', 'WARDS_BEDS', 'VIEW'),
    ('ADMIN', 'WARDS_BEDS', 'WRITE'),
    ('ADMIN', 'WARDS_BEDS', 'EDIT'),
    ('ADMIN', 'WARDS_BEDS', 'MANAGE'),
    ('ADMIN', 'WARD_ROOM_SETUP', 'VIEW'),
    ('ADMIN', 'WARD_ROOM_SETUP', 'WRITE'),
    ('ADMIN', 'WARD_ROOM_SETUP', 'EDIT'),
    ('ADMIN', 'WARD_ROOM_SETUP', 'MANAGE'),
    ('ADMIN', 'NURSE_ASSIGNMENTS', 'VIEW'),
    ('ADMIN', 'NURSE_ASSIGNMENTS', 'WRITE'),
    ('ADMIN', 'NURSE_ASSIGNMENTS', 'EDIT'),
    ('ADMIN', 'NURSE_ASSIGNMENTS', 'MANAGE'),
    ('ADMIN', 'USER_ACCOUNTS', 'VIEW'),
    ('ADMIN', 'USER_ACCOUNTS', 'WRITE'),
    ('ADMIN', 'USER_ACCOUNTS', 'EDIT'),
    ('ADMIN', 'USER_ACCOUNTS', 'MANAGE'),
    ('ADMIN', 'ROLES_PERMISSIONS', 'VIEW'),
    ('ADMIN', 'ROLES_PERMISSIONS', 'WRITE'),
    ('ADMIN', 'ROLES_PERMISSIONS', 'EDIT'),
    ('ADMIN', 'ROLES_PERMISSIONS', 'MANAGE'),
    ('ADMIN', 'AUDIT_LOGS', 'VIEW'),

    -- ADMISSION
    ('ADMISSION', 'ADMISSION_REQUESTS', 'VIEW'),
    ('ADMISSION', 'ADMISSION_REQUESTS', 'MANAGE'),
    ('ADMISSION', 'ADMISSIONS', 'VIEW'),
    ('ADMISSION', 'ADMISSIONS', 'WRITE'),
    ('ADMISSION', 'ADMISSIONS', 'EDIT'),
    ('ADMISSION', 'ADMISSIONS', 'MANAGE'),
    ('ADMISSION', 'WARDS_BEDS', 'VIEW'),
    ('ADMISSION', 'WARDS_BEDS', 'WRITE'),
    ('ADMISSION', 'WARDS_BEDS', 'EDIT'),

    -- DOCTOR
    ('DOCTOR', 'APPOINTMENTS', 'VIEW'),
    ('DOCTOR', 'ADMISSION_REQUESTS', 'VIEW'),
    ('DOCTOR', 'ADMISSION_REQUESTS', 'WRITE'),
    ('DOCTOR', 'ADMISSIONS', 'VIEW'),
    ('DOCTOR', 'NURSE_ASSIGNMENTS', 'VIEW'),

    -- SUPERVISOR
    ('SUPERVISOR', 'ADMISSIONS', 'VIEW'),
    ('SUPERVISOR', 'WARDS_BEDS', 'VIEW'),
    ('SUPERVISOR', 'NURSE_ASSIGNMENTS', 'VIEW'),
    ('SUPERVISOR', 'NURSE_ASSIGNMENTS', 'WRITE'),
    ('SUPERVISOR', 'NURSE_ASSIGNMENTS', 'EDIT'),

    -- NURSE
    ('NURSE', 'ADMISSIONS', 'VIEW'),
    ('NURSE', 'WARDS_BEDS', 'VIEW'),
    ('NURSE', 'NURSE_ASSIGNMENTS', 'VIEW'),

    -- FRONT_DESK
    ('FRONT_DESK', 'APPOINTMENTS', 'VIEW'),
    ('FRONT_DESK', 'APPOINTMENTS', 'WRITE'),
    ('FRONT_DESK', 'APPOINTMENTS', 'EDIT')
),
new_role_permissions AS (
    INSERT INTO role_permissions (role_id, module, enabled)
    SELECT DISTINCT roles.id, default_permissions.module, TRUE
    FROM default_permissions
    JOIN roles ON roles.name = default_permissions.role_name
    ON CONFLICT (role_id, module) DO NOTHING
    RETURNING id, role_id, module
)
INSERT INTO role_permission_actions (role_permission_id, action, allowed)
SELECT new_role_permissions.id, default_permissions.action, TRUE
FROM new_role_permissions
JOIN roles ON roles.id = new_role_permissions.role_id
JOIN default_permissions ON default_permissions.role_name = roles.name
    AND default_permissions.module = new_role_permissions.module;
