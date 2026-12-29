-- Seed reference data only. Existing rows are never overwritten.

INSERT INTO departments (code, name)
VALUES
    ('MED', 'Internal Medicine'),
    ('SUR', 'General Surgery'),
    ('PED', 'Pediatrics'),
    ('OBG', 'Obstetrics & Gynecology'),
    ('CAR', 'Cardiology'),
    ('PUL', 'Pulmonology'),
    ('ICU', 'Intensive Care')
ON CONFLICT (code) DO NOTHING;

-- Role names are stored canonically in uppercase and compared case-insensitively in services.
INSERT INTO roles (name, description)
VALUES
    ('SUPER_ADMIN', 'Full system access'),
    ('ADMIN', 'Administrative staff'),
    ('ADMISSION', 'Admission staff'),
    ('DOCTOR', 'Physician'),
    ('SUPERVISOR', 'Supervisory staff'),
    ('NURSE', 'Nursing staff'),
    ('FRONT_DESK', 'Front desk staff')
ON CONFLICT (name) DO NOTHING;
