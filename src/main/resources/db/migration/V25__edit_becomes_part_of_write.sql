-- Roles & permissions now has Read, Write and one special action for each module. Edit becomes part of Write.
-- Nobody loses access. A role that had only one of Write and Edit gets both, and that is written to the audit log.
-- Carrying out nursing tasks, which needed Edit, is now the special action (MANAGE) of Nursing Tasks.
CREATE TEMPORARY TABLE module_access ON COMMIT DROP AS
SELECT permissions.id,
       permissions.role_id,
       permissions.module,
       permissions.enabled,
       COALESCE(BOOL_OR(actions.allowed) FILTER (WHERE actions.action = 'VIEW'), FALSE)   AS can_view,
       COALESCE(BOOL_OR(actions.allowed) FILTER (WHERE actions.action = 'WRITE'), FALSE)  AS can_write,
       COALESCE(BOOL_OR(actions.allowed) FILTER (WHERE actions.action = 'EDIT'), FALSE)   AS can_edit,
       COALESCE(BOOL_OR(actions.allowed) FILTER (WHERE actions.action = 'MANAGE'), FALSE) AS can_manage
FROM role_permissions permissions
LEFT JOIN role_permission_actions actions ON actions.role_permission_id = permissions.id
GROUP BY permissions.id;

CREATE TEMPORARY TABLE new_module_access ON COMMIT DROP AS
SELECT id, role_id, module, enabled, can_view, can_write, can_edit, can_manage, new_write, new_manage,
       -- Write and the special action include Read, in the modules where they do something.
       can_view
           OR (new_write AND module NOT IN ('USER_ACCOUNTS', 'ROLES_PERMISSIONS', 'WARD_ROOM_SETUP', 'AUDIT_LOGS', 'LABS_IMAGING'))
           OR (new_manage AND module IN ('MEDICAL_RECORDS', 'APPOINTMENTS', 'ADMISSION_REQUESTS', 'NURSING_TASKS', 'PATIENT_ALERTS',
                                         'DISCHARGES', 'USER_ACCOUNTS', 'EMPLOYEES', 'ROLES_PERMISSIONS', 'WARD_ROOM_SETUP')) AS new_view
FROM (
    SELECT module_access.*,
           CASE
               -- Both did something here, so either one now gives Write.
               WHEN module IN ('PATIENTS', 'MEDICAL_RECORDS', 'APPOINTMENTS', 'ADMISSIONS', 'NURSE_ASSIGNMENTS',
                               'MEDICATION_ORDERS', 'TREATMENT_PLANS', 'PATIENT_ALERTS', 'EMPLOYEES') THEN can_write OR can_edit
               -- Only Edit did something here.
               WHEN module = 'WARDS_BEDS' THEN can_edit
               ELSE can_write
           END AS new_write,
           CASE
               WHEN module = 'NURSING_TASKS' THEN can_edit
               -- This one never worked without Write.
               WHEN module = 'MEDICAL_RECORDS' THEN can_manage AND (can_write OR can_edit)
               ELSE can_manage
           END AS new_manage
    FROM module_access
) merged;

INSERT INTO role_permission_actions (role_permission_id, action, allowed)
SELECT new_module_access.id, access.action, access.allowed
FROM new_module_access
CROSS JOIN LATERAL (VALUES ('VIEW', new_view), ('WRITE', new_write), ('MANAGE', new_manage)) AS access (action, allowed)
ON CONFLICT (role_permission_id, action) DO UPDATE SET allowed = EXCLUDED.allowed;

DELETE FROM role_permission_actions WHERE action = 'EDIT';

-- One audit log for each role that can do more than before.
INSERT INTO audit_logs (username, module, action, entity_type, entity_id, description, old_values, new_values)
SELECT 'System update', 'ROLES_PERMISSIONS', 'UPDATE_PERMISSIONS', 'ROLE', gains.role_id,
       'Edit became part of Write. ' || INITCAP(REPLACE(roles.name, '_', ' ')) || ' gained: '
           || STRING_AGG(INITCAP(REPLACE(gains.module, '_', ' ')) || ' (' || gains.gained || ')', ', ' ORDER BY gains.module),
       JSONB_OBJECT_AGG(gains.module, gains.old_access),
       JSONB_OBJECT_AGG(gains.module, gains.new_access)
FROM (
    SELECT role_id, module,
           CONCAT_WS(' and ',
               CASE WHEN new_view AND NOT can_view THEN 'read' END,
               CASE WHEN new_write AND NOT can_write AND module <> 'WARDS_BEDS' THEN 'add' END,
               CASE WHEN new_write AND NOT can_edit AND module IN ('PATIENTS', 'MEDICAL_RECORDS', 'APPOINTMENTS', 'ADMISSIONS',
                    'NURSE_ASSIGNMENTS', 'MEDICATION_ORDERS', 'TREATMENT_PLANS', 'PATIENT_ALERTS', 'EMPLOYEES') THEN 'edit' END) AS gained,
           JSONB_BUILD_OBJECT('VIEW', can_view, 'WRITE', can_write, 'EDIT', can_edit, 'MANAGE', can_manage) AS old_access,
           JSONB_BUILD_OBJECT('VIEW', new_view, 'WRITE', new_write, 'MANAGE', new_manage) AS new_access
    FROM new_module_access
    WHERE enabled
) gains
JOIN roles ON roles.id = gains.role_id
WHERE gains.gained <> '' AND roles.name <> 'SUPER_ADMIN'
GROUP BY gains.role_id, roles.name;
