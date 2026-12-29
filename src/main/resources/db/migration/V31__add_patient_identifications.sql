-- The IDs a patient showed. Slot 1 is the main ID; 2 and 3 are optional. The number is kept without spaces and hyphens.
CREATE TABLE patient_identifications (
    id                     BIGSERIAL PRIMARY KEY,
    patient_id             BIGINT      NOT NULL REFERENCES patients(id),
    slot                   SMALLINT    NOT NULL CHECK (slot BETWEEN 1 AND 3),
    id_type                VARCHAR(30) NOT NULL,
    id_number              VARCHAR(30) NOT NULL,
    document_id            UUID UNIQUE REFERENCES documents(id),
    -- When the patient agreed that the hospital keeps the picture, and who recorded it.
    consented_at           TIMESTAMP,
    consent_recorded_by_id BIGINT REFERENCES users(id),
    created_at             TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by             BIGINT,
    updated_at             TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by            BIGINT,
    CONSTRAINT uq_patient_identifications_slot UNIQUE (patient_id, slot),
    CONSTRAINT chk_patient_identifications_consent CHECK (document_id IS NULL OR consented_at IS NOT NULL)
);

-- Finds other patients with the same ID.
CREATE INDEX idx_patient_identifications_number ON patient_identifications (id_type, id_number);

-- Who may use the new Patient IDs permission from the start. Other roles do not see the IDs.
-- SUPER_ADMIN is not listed because it may always do everything.
WITH default_permissions (role_name, module, action) AS (VALUES
    ('ADMIN', 'PATIENT_IDS', 'VIEW'),
    ('ADMIN', 'PATIENT_IDS', 'WRITE'),
    ('ADMISSION', 'PATIENT_IDS', 'VIEW'),
    ('ADMISSION', 'PATIENT_IDS', 'WRITE'),
    ('FRONT_DESK', 'PATIENT_IDS', 'VIEW'),
    ('FRONT_DESK', 'PATIENT_IDS', 'WRITE')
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
