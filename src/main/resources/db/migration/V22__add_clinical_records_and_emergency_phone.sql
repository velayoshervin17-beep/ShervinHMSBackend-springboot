-- Notes written during an admission: progress notes, consultations and procedures. They are added, never changed.
CREATE TABLE clinical_records (
    id           BIGSERIAL PRIMARY KEY,
    patient_id   BIGINT NOT NULL REFERENCES patients(id),
    admission_id BIGINT NOT NULL REFERENCES admissions(id),
    type         VARCHAR(30) NOT NULL,
    note         TEXT NOT NULL,
    recorded_at  TIMESTAMP NOT NULL,
    author_id    BIGINT NOT NULL REFERENCES users(id),
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by   BIGINT,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by  BIGINT,
    CONSTRAINT chk_clinical_record_type CHECK (type IN ('PROGRESS_NOTE', 'CONSULTATION', 'PROCEDURE_NOTE'))
);
CREATE INDEX idx_clinical_records_patient ON clinical_records(patient_id, recorded_at DESC);

-- emergency_contact keeps the name, and the number gets its own column.
ALTER TABLE patients ADD COLUMN emergency_contact_phone VARCHAR(30);

-- Moves a number at the end of the old text, such as "Maria Santos (wife) 0917 555 2184", into the new column.
-- Text that does not clearly end in one number is left as it is.
UPDATE patients
SET emergency_contact_phone = BTRIM(SUBSTRING(emergency_contact FROM '\+?[0-9][0-9 ()-]{5,28}$')),
    emergency_contact = NULLIF(BTRIM(REGEXP_REPLACE(emergency_contact, '\+?[0-9][0-9 ()-]{5,28}$', ''), ' ,:;/-'), '')
WHERE emergency_contact ~ '\+?[0-9][0-9 ()-]{5,28}$'
  AND REGEXP_REPLACE(emergency_contact, '\+?[0-9][0-9 ()-]{5,28}$', '') !~ '[0-9]';
