-- Outpatient (OPD) clinical workflow. Everything here is new: inpatient admissions,
-- vital_signs and clinical_records stay untouched. An OPD visit starts from a checked-in
-- appointment whose guest has already been linked to a patient record.

CREATE TABLE outpatient_visits (
    id                BIGSERIAL PRIMARY KEY,
    visit_no          VARCHAR(20) UNIQUE,
    appointment_id    BIGINT NOT NULL UNIQUE REFERENCES appointments(id),
    patient_id        BIGINT NOT NULL REFERENCES patients(id),
    doctor_profile_id BIGINT NOT NULL REFERENCES doctor_profiles(id),
    status            VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    started_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at      TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_outpatient_visits_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'CANCELLED'))
);
CREATE INDEX idx_outpatient_visits_patient ON outpatient_visits(patient_id, started_at DESC);
CREATE INDEX idx_outpatient_visits_doctor ON outpatient_visits(doctor_profile_id, started_at DESC);
CREATE INDEX idx_outpatient_visits_started ON outpatient_visits(started_at DESC);

-- Consultation notes written during an OPD visit. Added, never changed, like clinical_records.
CREATE TABLE outpatient_consultations (
    id                  BIGSERIAL PRIMARY KEY,
    outpatient_visit_id BIGINT NOT NULL REFERENCES outpatient_visits(id),
    patient_id          BIGINT NOT NULL REFERENCES patients(id),
    type                VARCHAR(30) NOT NULL,
    diagnosis           TEXT NOT NULL,
    plan                TEXT,
    note                TEXT NOT NULL,
    recorded_at         TIMESTAMP NOT NULL,
    author_id           BIGINT NOT NULL REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_outpatient_consultations_type CHECK (type IN ('PROGRESS_NOTE', 'CONSULTATION', 'PROCEDURE_NOTE'))
);
CREATE INDEX idx_outpatient_consultations_patient ON outpatient_consultations(patient_id, recorded_at DESC);
CREATE INDEX idx_outpatient_consultations_visit ON outpatient_consultations(outpatient_visit_id, recorded_at DESC);

-- OPD prescriptions. Kept per patient so doctors can look back at earlier prescriptions.
CREATE TABLE outpatient_prescriptions (
    id                    BIGSERIAL PRIMARY KEY,
    outpatient_visit_id   BIGINT NOT NULL REFERENCES outpatient_visits(id),
    patient_id            BIGINT NOT NULL REFERENCES patients(id),
    medication_name       VARCHAR(150) NOT NULL,
    dose                  VARCHAR(60) NOT NULL,
    unit                  VARCHAR(30),
    route                 VARCHAR(60),
    frequency             VARCHAR(100) NOT NULL,
    duration              VARCHAR(100),
    instructions          TEXT,
    prescribing_doctor_id BIGINT NOT NULL REFERENCES users(id),
    prescribed_at         TIMESTAMP NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT
);
CREATE INDEX idx_outpatient_prescriptions_patient ON outpatient_prescriptions(patient_id, prescribed_at DESC);
CREATE INDEX idx_outpatient_prescriptions_visit ON outpatient_prescriptions(outpatient_visit_id, prescribed_at DESC);

-- OPD vital signs carry the same measurements as vital_signs, but belong to a visit instead of an admission.
-- Range checks reject impossible values only; they are not clinical thresholds.
CREATE TABLE outpatient_vital_signs (
    id                  BIGSERIAL PRIMARY KEY,
    outpatient_visit_id BIGINT NOT NULL REFERENCES outpatient_visits(id),
    recorded_at         TIMESTAMP NOT NULL,
    systolic            INTEGER NOT NULL,
    diastolic           INTEGER NOT NULL,
    heart_rate          INTEGER NOT NULL,
    respiratory_rate    INTEGER NOT NULL,
    temperature         NUMERIC(4, 1) NOT NULL,
    spo2                INTEGER NOT NULL,
    pain_score          INTEGER,
    weight_kg           NUMERIC(5, 2),
    notes               TEXT,
    recorded_by_id      BIGINT NOT NULL REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_outpatient_vital_signs_bp CHECK (systolic > diastolic AND diastolic >= 0),
    CONSTRAINT chk_outpatient_vital_signs_spo2 CHECK (spo2 BETWEEN 0 AND 100),
    CONSTRAINT chk_outpatient_vital_signs_pain CHECK (pain_score IS NULL OR pain_score BETWEEN 0 AND 10),
    CONSTRAINT chk_outpatient_vital_signs_weight CHECK (weight_kg IS NULL OR weight_kg > 0)
);
CREATE INDEX idx_outpatient_vital_signs_visit ON outpatient_vital_signs(outpatient_visit_id, recorded_at DESC);
