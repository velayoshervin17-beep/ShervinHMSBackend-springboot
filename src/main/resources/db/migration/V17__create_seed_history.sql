-- Remembers which seeders have run, so that each one runs once per database.
-- To run a seeder again, delete its row.
CREATE TABLE seed_history (
    seeder      VARCHAR(50) PRIMARY KEY,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Databases that were seeded before this table existed.
INSERT INTO seed_history (seeder)
SELECT 'SUPER_ADMIN'
WHERE EXISTS (SELECT 1 FROM users u JOIN roles r ON r.id = u.role_id WHERE r.name = 'SUPER_ADMIN');

INSERT INTO seed_history (seeder)
SELECT 'DEMO_DATA'
WHERE EXISTS (SELECT 1 FROM doctor_profiles WHERE license_no = 'TEST-DOC-1')
   OR EXISTS (SELECT 1 FROM employees WHERE employee_no = 'TEST-ADMIN');
