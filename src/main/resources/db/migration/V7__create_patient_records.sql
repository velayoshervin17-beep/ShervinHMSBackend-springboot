-- Patient registration details. The placeholder patients table from V5 had only an id.
-- If patients already holds rows, this stops without changing anything: those rows have no name to fill in.
ALTER TABLE patients
    ADD COLUMN patient_no        VARCHAR(30)  NOT NULL UNIQUE,
    ADD COLUMN first_name        VARCHAR(100) NOT NULL,
    ADD COLUMN last_name         VARCHAR(100) NOT NULL,
    ADD COLUMN middle_name       VARCHAR(100),
    ADD COLUMN middle_initial    VARCHAR(10),
    ADD COLUMN suffix            VARCHAR(30),
    ADD COLUMN date_of_birth     DATE         NOT NULL,
    ADD COLUMN sex               VARCHAR(10)  NOT NULL,
    ADD COLUMN phone             VARCHAR(30)  NOT NULL,
    ADD COLUMN address           VARCHAR(255),
    ADD COLUMN emergency_contact VARCHAR(255),
    ADD COLUMN blood_type        VARCHAR(10),
    ADD COLUMN status            VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN registered_on     DATE         NOT NULL DEFAULT CURRENT_DATE,
    ADD CONSTRAINT chk_patients_name_not_blank CHECK (
        LENGTH(BTRIM(first_name)) > 0 AND LENGTH(BTRIM(last_name)) > 0
    ),
    ADD CONSTRAINT chk_patients_sex CHECK (sex IN ('FEMALE', 'MALE')),
    ADD CONSTRAINT chk_patients_status CHECK (status IN ('ACTIVE', 'INACTIVE'));
CREATE INDEX idx_patients_name ON patients(last_name, first_name);

CREATE TABLE patient_allergies (
    id          BIGSERIAL PRIMARY KEY,
    patient_id  BIGINT NOT NULL REFERENCES patients(id),
    allergen    VARCHAR(150) NOT NULL,
    reaction    VARCHAR(255),
    severity    VARCHAR(20) NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_patient_allergy_severity CHECK (severity IN ('MILD', 'MODERATE', 'SEVERE'))
);
CREATE INDEX idx_patient_allergies_patient ON patient_allergies(patient_id);

-- Banner tags. ALLERGY tags follow their allergy record; the others are entered by staff.
CREATE TABLE patient_flags (
    id          BIGSERIAL PRIMARY KEY,
    patient_id  BIGINT NOT NULL REFERENCES patients(id),
    allergy_id  BIGINT UNIQUE REFERENCES patient_allergies(id),
    type        VARCHAR(20) NOT NULL,
    label       VARCHAR(160) NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_patient_flag_type CHECK (type IN ('ALLERGY', 'FALL', 'INFECTION', 'CONDITION')),
    CONSTRAINT chk_patient_flag_allergy CHECK ((type = 'ALLERGY') = (allergy_id IS NOT NULL))
);
CREATE INDEX idx_patient_flags_patient ON patient_flags(patient_id);

CREATE TABLE medical_histories (
    id             BIGSERIAL PRIMARY KEY,
    patient_id     BIGINT NOT NULL REFERENCES patients(id),
    type           VARCHAR(30) NOT NULL,
    condition_name VARCHAR(255) NOT NULL,
    since          VARCHAR(30),
    notes          TEXT,
    recorded_by_id BIGINT NOT NULL REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_medical_history_type CHECK (type IN ('CHRONIC_CONDITION', 'SURGERY', 'FAMILY_HISTORY', 'OTHER'))
);
CREATE INDEX idx_medical_histories_patient ON medical_histories(patient_id);
