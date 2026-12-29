-- Staff ask for leave and an administrator decides. Only an approved leave (ACTIVE) takes someone off the schedule.
ALTER TABLE staff_absences DROP CONSTRAINT chk_staff_absence_type;
UPDATE staff_absences SET type = 'LEAVE' WHERE type = 'APPROVED_LEAVE';
ALTER TABLE staff_absences ADD CONSTRAINT chk_staff_absence_type CHECK (type IN ('LEAVE', 'EMERGENCY'));

ALTER TABLE staff_absences DROP CONSTRAINT chk_staff_absence_status;
ALTER TABLE staff_absences ADD CONSTRAINT chk_staff_absence_status
    CHECK (status IN ('REQUESTED', 'ACTIVE', 'DECLINED', 'CANCELLED'));

ALTER TABLE staff_absences ADD COLUMN decline_reason VARCHAR(500);

-- Who may do what with leave. VIEW: ask for their own. WRITE: ask for nurses and report an emergency absence.
-- MANAGE: approve, decline, change and cancel the leave of everyone.
WITH default_permissions (role_name, module, action) AS (
    VALUES
    ('SUPER_ADMIN', 'STAFF_LEAVE', 'VIEW'),
    ('SUPER_ADMIN', 'STAFF_LEAVE', 'WRITE'),
    ('SUPER_ADMIN', 'STAFF_LEAVE', 'MANAGE'),
    ('ADMIN', 'STAFF_LEAVE', 'VIEW'),
    ('ADMIN', 'STAFF_LEAVE', 'WRITE'),
    ('ADMIN', 'STAFF_LEAVE', 'MANAGE'),
    ('SUPERVISOR', 'STAFF_LEAVE', 'VIEW'),
    ('SUPERVISOR', 'STAFF_LEAVE', 'WRITE'),
    ('DOCTOR', 'STAFF_LEAVE', 'VIEW'),
    ('NURSE', 'STAFF_LEAVE', 'VIEW')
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
