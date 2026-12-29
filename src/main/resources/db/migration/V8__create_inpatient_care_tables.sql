-- Vital signs. Range checks reject impossible values only; they are not clinical thresholds.
CREATE TABLE vital_signs (
    id               BIGSERIAL PRIMARY KEY,
    admission_id     BIGINT NOT NULL REFERENCES admissions(id),
    recorded_at      TIMESTAMP NOT NULL,
    systolic         INTEGER NOT NULL,
    diastolic        INTEGER NOT NULL,
    heart_rate       INTEGER NOT NULL,
    respiratory_rate INTEGER NOT NULL,
    temperature      NUMERIC(4, 1) NOT NULL,
    spo2             INTEGER NOT NULL,
    pain_score       INTEGER,
    weight_kg        NUMERIC(5, 2),
    notes            TEXT,
    recorded_by_id   BIGINT NOT NULL REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_vital_signs_bp CHECK (systolic > diastolic AND diastolic >= 0),
    CONSTRAINT chk_vital_signs_spo2 CHECK (spo2 BETWEEN 0 AND 100),
    CONSTRAINT chk_vital_signs_pain CHECK (pain_score IS NULL OR pain_score BETWEEN 0 AND 10),
    CONSTRAINT chk_vital_signs_weight CHECK (weight_kg IS NULL OR weight_kg > 0)
);
CREATE INDEX idx_vital_signs_admission ON vital_signs(admission_id, recorded_at);

-- Care timeline. Vitals, doses and completed tasks add rows here.
CREATE TABLE care_activities (
    id              BIGSERIAL PRIMARY KEY,
    admission_id    BIGINT NOT NULL REFERENCES admissions(id),
    performed_at    TIMESTAMP NOT NULL,
    activity        VARCHAR(400) NOT NULL,
    notes           TEXT,
    status          VARCHAR(20) NOT NULL DEFAULT 'COMPLETED',
    performed_by_id BIGINT NOT NULL REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_care_activity_status CHECK (status IN ('COMPLETED', 'NOT_GIVEN', 'REFUSED', 'HELD', 'DELAYED'))
);
CREATE INDEX idx_care_activities_admission ON care_activities(admission_id, performed_at);

-- Diagnosis, goals and review date. Each save is a new version.
CREATE TABLE treatment_plans (
    id                BIGSERIAL PRIMARY KEY,
    admission_id      BIGINT NOT NULL REFERENCES admissions(id),
    version           INTEGER NOT NULL,
    diagnosis         TEXT NOT NULL,
    goals             TEXT,
    instructions      TEXT,
    expected_duration VARCHAR(100),
    review_date       DATE,
    change_note       VARCHAR(500),
    status            VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    doctor_profile_id BIGINT NOT NULL REFERENCES doctor_profiles(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT uq_treatment_plan_version UNIQUE (admission_id, version),
    CONSTRAINT chk_treatment_plan_status CHECK (status IN ('ACTIVE', 'ON_HOLD', 'COMPLETED', 'DISCONTINUED', 'SUPERSEDED'))
);

CREATE TABLE medication_orders (
    id                    BIGSERIAL PRIMARY KEY,
    admission_id          BIGINT NOT NULL REFERENCES admissions(id),
    medication_name       VARCHAR(150) NOT NULL,
    dose                  VARCHAR(50) NOT NULL,
    unit                  VARCHAR(30) NOT NULL,
    route                 VARCHAR(50) NOT NULL,
    frequency             VARCHAR(100) NOT NULL,
    start_date            DATE NOT NULL,
    end_date              DATE,
    instructions          TEXT,
    prescribing_doctor_id BIGINT NOT NULL REFERENCES doctor_profiles(id),
    status                VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_medication_order_dates CHECK (end_date IS NULL OR end_date >= start_date),
    CONSTRAINT chk_medication_order_status CHECK (status IN ('ACTIVE', 'ON_HOLD', 'DISCONTINUED'))
);
CREATE INDEX idx_medication_orders_admission ON medication_orders(admission_id);

CREATE TABLE medication_order_times (
    medication_order_id BIGINT NOT NULL REFERENCES medication_orders(id) ON DELETE CASCADE,
    scheduled_time      TIME NOT NULL,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_medication_order_times PRIMARY KEY (medication_order_id, scheduled_time)
);

-- One row per scheduled dose; the unique key stops a dose from being recorded twice.
CREATE TABLE medication_administrations (
    id                  BIGSERIAL PRIMARY KEY,
    medication_order_id BIGINT NOT NULL REFERENCES medication_orders(id),
    dose_date           DATE NOT NULL,
    scheduled_time      TIME NOT NULL,
    status              VARCHAR(20) NOT NULL,
    administered_at     TIMESTAMP NOT NULL,
    notes               TEXT,
    administered_by_id  BIGINT NOT NULL REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT uq_medication_administration_dose UNIQUE (medication_order_id, dose_date, scheduled_time),
    CONSTRAINT chk_medication_administration_status CHECK (status IN ('GIVEN', 'NOT_GIVEN', 'REFUSED', 'HELD', 'DELAYED')),
    CONSTRAINT chk_medication_administration_reason CHECK (status = 'GIVEN' OR notes IS NOT NULL)
);

CREATE TABLE nursing_care_plans (
    id           BIGSERIAL PRIMARY KEY,
    admission_id BIGINT NOT NULL REFERENCES admissions(id),
    care_need    VARCHAR(255) NOT NULL,
    goal         TEXT,
    intervention TEXT NOT NULL,
    frequency    VARCHAR(100),
    assigned_to  VARCHAR(150),
    start_date   DATE NOT NULL,
    review_date  DATE,
    status       VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_nursing_care_plan_status CHECK (status IN ('ACTIVE', 'ON_HOLD', 'COMPLETED', 'DISCONTINUED'))
);
CREATE INDEX idx_nursing_care_plans_admission ON nursing_care_plans(admission_id);

-- Overdue is calculated from due_at when tasks are read; it is not a stored status.
CREATE TABLE nursing_tasks (
    id               BIGSERIAL PRIMARY KEY,
    admission_id     BIGINT NOT NULL REFERENCES admissions(id),
    nurse_profile_id BIGINT NOT NULL REFERENCES nurse_profiles(id),
    task             VARCHAR(255) NOT NULL,
    due_at           TIMESTAMP NOT NULL,
    frequency        VARCHAR(100) NOT NULL,
    priority         VARCHAR(20) NOT NULL DEFAULT 'ROUTINE',
    status           VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    notes            TEXT,
    completed_at     TIMESTAMP,
    completed_by_id  BIGINT REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_nursing_task_priority CHECK (priority IN ('ROUTINE', 'HIGH', 'URGENT')),
    CONSTRAINT chk_nursing_task_status CHECK (status IN ('PENDING', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'))
);
CREATE INDEX idx_nursing_tasks_admission ON nursing_tasks(admission_id);
CREATE INDEX idx_nursing_tasks_nurse_status ON nursing_tasks(nurse_profile_id, status);

CREATE TABLE patient_alerts (
    id                    BIGSERIAL PRIMARY KEY,
    admission_id          BIGINT NOT NULL REFERENCES admissions(id),
    category              VARCHAR(30) NOT NULL,
    description           TEXT NOT NULL,
    symptoms              TEXT,
    vitals                VARCHAR(255),
    actions_taken         TEXT,
    notes                 TEXT,
    urgent                BOOLEAN NOT NULL DEFAULT FALSE,
    status                VARCHAR(20) NOT NULL DEFAULT 'NEW',
    reported_at           TIMESTAMP NOT NULL,
    reported_by_id        BIGINT NOT NULL REFERENCES users(id),
    responsible_doctor_id BIGINT NOT NULL REFERENCES doctor_profiles(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_patient_alert_category CHECK (category IN ('CHANGE_IN_CONDITION', 'ABNORMAL_OBSERVATION', 'MEDICATION_ISSUE', 'FALL_INJURY', 'EQUIPMENT_PROBLEM', 'OTHER')),
    CONSTRAINT chk_patient_alert_status CHECK (status IN ('NEW', 'ACKNOWLEDGED', 'UNDER_REVIEW', 'RESOLVED'))
);
CREATE INDEX idx_patient_alerts_admission ON patient_alerts(admission_id);
CREATE INDEX idx_patient_alerts_status ON patient_alerts(status);

CREATE TABLE patient_alert_events (
    id              BIGSERIAL PRIMARY KEY,
    alert_id        BIGINT NOT NULL REFERENCES patient_alerts(id),
    event_at        TIMESTAMP NOT NULL,
    status          VARCHAR(20) NOT NULL,
    description     TEXT NOT NULL,
    performed_by_id BIGINT NOT NULL REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT
);
CREATE INDEX idx_patient_alert_events_alert ON patient_alert_events(alert_id);
