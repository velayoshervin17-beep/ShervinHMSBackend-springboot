-- What each role may do from the start in the patient care modules: one line per role, module and action.
-- Anything not listed is not allowed. SUPER_ADMIN is not listed because it may always do everything.
-- A role that already has saved permissions for a module keeps them unchanged.
WITH default_permissions (role_name, module, action) AS (VALUES
    -- ADMIN
    ('ADMIN', 'PATIENTS', 'VIEW'),
    ('ADMIN', 'PATIENTS', 'WRITE'),
    ('ADMIN', 'PATIENTS', 'EDIT'),
    ('ADMIN', 'PATIENTS', 'MANAGE'),
    ('ADMIN', 'MEDICAL_RECORDS', 'VIEW'),
    ('ADMIN', 'MEDICAL_RECORDS', 'WRITE'),
    ('ADMIN', 'MEDICAL_RECORDS', 'EDIT'),
    ('ADMIN', 'MEDICAL_RECORDS', 'MANAGE'),
    ('ADMIN', 'VITAL_SIGNS', 'VIEW'),
    ('ADMIN', 'VITAL_SIGNS', 'WRITE'),
    ('ADMIN', 'VITAL_SIGNS', 'EDIT'),
    ('ADMIN', 'VITAL_SIGNS', 'MANAGE'),
    ('ADMIN', 'TREATMENT_PLANS', 'VIEW'),
    ('ADMIN', 'TREATMENT_PLANS', 'WRITE'),
    ('ADMIN', 'TREATMENT_PLANS', 'EDIT'),
    ('ADMIN', 'TREATMENT_PLANS', 'MANAGE'),
    ('ADMIN', 'MEDICATION_ORDERS', 'VIEW'),
    ('ADMIN', 'MEDICATION_ORDERS', 'WRITE'),
    ('ADMIN', 'MEDICATION_ORDERS', 'EDIT'),
    ('ADMIN', 'MEDICATION_ORDERS', 'MANAGE'),
    ('ADMIN', 'MEDICATION_ADMINISTRATION', 'VIEW'),
    ('ADMIN', 'MEDICATION_ADMINISTRATION', 'WRITE'),
    ('ADMIN', 'MEDICATION_ADMINISTRATION', 'EDIT'),
    ('ADMIN', 'MEDICATION_ADMINISTRATION', 'MANAGE'),
    ('ADMIN', 'NURSING_TASKS', 'VIEW'),
    ('ADMIN', 'NURSING_TASKS', 'WRITE'),
    ('ADMIN', 'NURSING_TASKS', 'EDIT'),
    ('ADMIN', 'NURSING_TASKS', 'MANAGE'),
    ('ADMIN', 'PATIENT_ALERTS', 'VIEW'),
    ('ADMIN', 'PATIENT_ALERTS', 'WRITE'),
    ('ADMIN', 'PATIENT_ALERTS', 'EDIT'),
    ('ADMIN', 'PATIENT_ALERTS', 'MANAGE'),
    ('ADMIN', 'DISCHARGES', 'VIEW'),
    ('ADMIN', 'DISCHARGES', 'WRITE'),
    ('ADMIN', 'DISCHARGES', 'EDIT'),
    ('ADMIN', 'DISCHARGES', 'MANAGE'),

    -- ADMISSION
    ('ADMISSION', 'PATIENTS', 'VIEW'),
    ('ADMISSION', 'PATIENTS', 'WRITE'),
    ('ADMISSION', 'PATIENTS', 'EDIT'),
    ('ADMISSION', 'DISCHARGES', 'VIEW'),
    ('ADMISSION', 'DISCHARGES', 'MANAGE'),

    -- DOCTOR
    ('DOCTOR', 'PATIENTS', 'VIEW'),
    ('DOCTOR', 'MEDICAL_RECORDS', 'VIEW'),
    ('DOCTOR', 'MEDICAL_RECORDS', 'WRITE'),
    ('DOCTOR', 'MEDICAL_RECORDS', 'EDIT'),
    ('DOCTOR', 'VITAL_SIGNS', 'VIEW'),
    ('DOCTOR', 'TREATMENT_PLANS', 'VIEW'),
    ('DOCTOR', 'TREATMENT_PLANS', 'WRITE'),
    ('DOCTOR', 'TREATMENT_PLANS', 'EDIT'),
    ('DOCTOR', 'MEDICATION_ORDERS', 'VIEW'),
    ('DOCTOR', 'MEDICATION_ORDERS', 'WRITE'),
    ('DOCTOR', 'MEDICATION_ORDERS', 'EDIT'),
    ('DOCTOR', 'MEDICATION_ADMINISTRATION', 'VIEW'),
    ('DOCTOR', 'NURSING_TASKS', 'VIEW'),
    ('DOCTOR', 'NURSING_TASKS', 'WRITE'),
    ('DOCTOR', 'PATIENT_ALERTS', 'VIEW'),
    ('DOCTOR', 'PATIENT_ALERTS', 'WRITE'),
    ('DOCTOR', 'PATIENT_ALERTS', 'EDIT'),
    ('DOCTOR', 'PATIENT_ALERTS', 'MANAGE'),
    ('DOCTOR', 'DISCHARGES', 'VIEW'),
    ('DOCTOR', 'DISCHARGES', 'WRITE'),

    -- SUPERVISOR
    ('SUPERVISOR', 'PATIENTS', 'VIEW'),
    ('SUPERVISOR', 'MEDICAL_RECORDS', 'VIEW'),
    ('SUPERVISOR', 'MEDICAL_RECORDS', 'WRITE'),
    ('SUPERVISOR', 'MEDICAL_RECORDS', 'EDIT'),
    ('SUPERVISOR', 'VITAL_SIGNS', 'VIEW'),
    ('SUPERVISOR', 'VITAL_SIGNS', 'WRITE'),
    ('SUPERVISOR', 'TREATMENT_PLANS', 'VIEW'),
    ('SUPERVISOR', 'MEDICATION_ORDERS', 'VIEW'),
    ('SUPERVISOR', 'MEDICATION_ADMINISTRATION', 'VIEW'),
    ('SUPERVISOR', 'MEDICATION_ADMINISTRATION', 'WRITE'),
    ('SUPERVISOR', 'NURSING_TASKS', 'VIEW'),
    ('SUPERVISOR', 'NURSING_TASKS', 'WRITE'),
    ('SUPERVISOR', 'NURSING_TASKS', 'EDIT'),
    ('SUPERVISOR', 'PATIENT_ALERTS', 'VIEW'),
    ('SUPERVISOR', 'PATIENT_ALERTS', 'WRITE'),
    ('SUPERVISOR', 'PATIENT_ALERTS', 'EDIT'),
    ('SUPERVISOR', 'PATIENT_ALERTS', 'MANAGE'),
    ('SUPERVISOR', 'DISCHARGES', 'VIEW'),

    -- NURSE
    ('NURSE', 'PATIENTS', 'VIEW'),
    ('NURSE', 'MEDICAL_RECORDS', 'VIEW'),
    ('NURSE', 'MEDICAL_RECORDS', 'WRITE'),
    ('NURSE', 'MEDICAL_RECORDS', 'EDIT'),
    ('NURSE', 'VITAL_SIGNS', 'VIEW'),
    ('NURSE', 'VITAL_SIGNS', 'WRITE'),
    ('NURSE', 'TREATMENT_PLANS', 'VIEW'),
    ('NURSE', 'MEDICATION_ORDERS', 'VIEW'),
    ('NURSE', 'MEDICATION_ADMINISTRATION', 'VIEW'),
    ('NURSE', 'MEDICATION_ADMINISTRATION', 'WRITE'),
    ('NURSE', 'NURSING_TASKS', 'VIEW'),
    ('NURSE', 'NURSING_TASKS', 'WRITE'),
    ('NURSE', 'NURSING_TASKS', 'EDIT'),
    ('NURSE', 'PATIENT_ALERTS', 'VIEW'),
    ('NURSE', 'PATIENT_ALERTS', 'WRITE'),
    ('NURSE', 'PATIENT_ALERTS', 'EDIT'),
    ('NURSE', 'DISCHARGES', 'VIEW'),

    -- FRONT_DESK
    ('FRONT_DESK', 'PATIENTS', 'VIEW'),
    ('FRONT_DESK', 'PATIENTS', 'WRITE'),
    ('FRONT_DESK', 'PATIENTS', 'EDIT')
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
