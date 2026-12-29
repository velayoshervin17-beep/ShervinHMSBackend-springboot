-- Every employee gets a number. New employees get theirs from the application, in the same format.
UPDATE employees
SET employee_no = 'EMP-' || LPAD(id::TEXT, 6, '0')
WHERE employee_no IS NULL
  AND NOT EXISTS (SELECT 1 FROM employees taken WHERE taken.employee_no = 'EMP-' || LPAD(employees.id::TEXT, 6, '0'));

-- A doctor may register a patient, because a doctor may also request the admission.
INSERT INTO role_permission_actions (role_permission_id, action, allowed)
SELECT role_permissions.id, 'WRITE', TRUE
FROM role_permissions
JOIN roles ON roles.id = role_permissions.role_id
WHERE roles.name = 'DOCTOR'
  AND role_permissions.module = 'PATIENTS'
ON CONFLICT (role_permission_id, action) DO UPDATE SET allowed = TRUE;

-- The employee record shows the department that doctors and nurses already have on their profile.
UPDATE employees
SET department = departments.name
FROM (
    SELECT employee_id, department_id FROM doctor_profiles WHERE active
    UNION
    SELECT employee_id, department_id FROM nurse_profiles WHERE active
) profiles
JOIN departments ON departments.id = profiles.department_id
WHERE profiles.employee_id = employees.id
  AND employees.department IS NULL;
