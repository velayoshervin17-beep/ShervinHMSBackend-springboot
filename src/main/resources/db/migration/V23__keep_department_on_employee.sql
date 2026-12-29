-- A person's department was kept twice: as text on the employee, and as a link on the doctor or nurse profile.
-- It is now kept once, as a link on the employee, because every employee can have one.
ALTER TABLE employees ADD COLUMN department_id BIGINT REFERENCES departments(id);

-- The profile in use wins, then the text on the employee, then a profile that is switched off.
UPDATE employees e
SET department_id = COALESCE(
    (SELECT p.department_id FROM doctor_profiles p WHERE p.employee_id = e.id AND p.active),
    (SELECT p.department_id FROM nurse_profiles p WHERE p.employee_id = e.id AND p.active),
    (SELECT MIN(d.id) FROM departments d WHERE LOWER(d.name) = LOWER(TRIM(e.department))),
    (SELECT p.department_id FROM doctor_profiles p WHERE p.employee_id = e.id),
    (SELECT p.department_id FROM nurse_profiles p WHERE p.employee_id = e.id)
);

-- A department that was typed by hand and is not in the list yet is added to it, so nothing is lost.
INSERT INTO departments (code, name)
SELECT 'D' || LPAD((ROW_NUMBER() OVER (ORDER BY typed.name))::TEXT, 4, '0'), typed.name
FROM (
    SELECT MIN(TRIM(department)) AS name
    FROM employees
    WHERE department_id IS NULL AND TRIM(department) <> ''
    GROUP BY LOWER(TRIM(department))
) typed;

UPDATE employees e
SET department_id = d.id
FROM departments d
WHERE e.department_id IS NULL AND LOWER(d.name) = LOWER(TRIM(e.department));

ALTER TABLE employees DROP COLUMN department;
ALTER TABLE doctor_profiles DROP COLUMN department_id;
ALTER TABLE nurse_profiles DROP COLUMN department_id;
CREATE INDEX idx_employees_department ON employees(department_id);
