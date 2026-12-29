-- Additive staff profiles, scheduling, appointments, and admission workflow tables.
-- Existing Employee fields and V1-V4 are not modified.

-- Staff role assignment. Employee can exist and have a role before a User account is created.
CREATE TABLE employee_roles (
    employee_id BIGINT PRIMARY KEY REFERENCES employees(id) ON DELETE CASCADE,
    role_id     BIGINT NOT NULL REFERENCES roles(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT
);
CREATE INDEX idx_employee_roles_role_id ON employee_roles(role_id);

-- Clinical departments.
CREATE TABLE departments (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(10) NOT NULL UNIQUE,
    name        VARCHAR(150) NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT
);

-- Role-specific staff profiles. Sparse role columns stay off employees.
CREATE TABLE doctor_profiles (
    id           BIGSERIAL PRIMARY KEY,
    employee_id  BIGINT NOT NULL UNIQUE REFERENCES employees(id) ON DELETE CASCADE,
    department_id BIGINT NOT NULL REFERENCES departments(id),
    specialty    VARCHAR(150),
    license_no   VARCHAR(80),
    prc_no       VARCHAR(80),
    room         VARCHAR(50),
    slot_minutes INTEGER,
    active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by   BIGINT,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by  BIGINT,
    CONSTRAINT chk_doctor_slot_minutes CHECK (slot_minutes IS NULL OR slot_minutes > 0)
);
CREATE INDEX idx_doctor_profiles_department ON doctor_profiles(department_id);

CREATE TABLE nurse_profiles (
    id            BIGSERIAL PRIMARY KEY,
    employee_id   BIGINT NOT NULL UNIQUE REFERENCES employees(id) ON DELETE CASCADE,
    department_id BIGINT NOT NULL REFERENCES departments(id),
    license_no    VARCHAR(80),
    shift         VARCHAR(50),
    active        BOOLEAN NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by    BIGINT,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by   BIGINT
);
CREATE INDEX idx_nurse_profiles_department ON nurse_profiles(department_id);

-- Doctor availability.
CREATE TABLE physician_schedules (
    id               BIGSERIAL PRIMARY KEY,
    doctor_profile_id BIGINT NOT NULL REFERENCES doctor_profiles(id) ON DELETE CASCADE,
    start_time       TIME NOT NULL,
    end_time         TIME NOT NULL,
    slot_minutes     INTEGER NOT NULL,
    room             VARCHAR(50),
    active           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by       BIGINT,
    updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by      BIGINT,
    CONSTRAINT chk_schedule_time_order CHECK (end_time > start_time),
    CONSTRAINT chk_schedule_slot_minutes CHECK (slot_minutes > 0)
);
CREATE INDEX idx_physician_schedules_doctor ON physician_schedules(doctor_profile_id);

CREATE TABLE physician_schedule_days (
    schedule_id BIGINT NOT NULL REFERENCES physician_schedules(id) ON DELETE CASCADE,
    day_of_week VARCHAR(3) NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_physician_schedule_days PRIMARY KEY (schedule_id, day_of_week),
    CONSTRAINT chk_schedule_day CHECK (day_of_week IN ('MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN'))
);
CREATE INDEX idx_physician_schedule_days_day ON physician_schedule_days(day_of_week, schedule_id);

-- Minimal placeholders for domains not implemented yet. These keep foreign keys real.
CREATE TABLE patients (
    id          BIGSERIAL PRIMARY KEY,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT
);

CREATE TABLE wards (
    id          BIGSERIAL PRIMARY KEY,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT
);

CREATE TABLE beds (
    id          BIGSERIAL PRIMARY KEY,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT
);

-- Appointment numbering: one counter row per year, locked by the service.
CREATE TABLE appointment_number_sequences (
    year        INTEGER PRIMARY KEY,
    next_value  INTEGER NOT NULL DEFAULT 1,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_appointment_seq_value CHECK (next_value > 0)
);

CREATE TABLE appointments (
    id               BIGSERIAL PRIMARY KEY,
    appointment_no   VARCHAR(20) NOT NULL UNIQUE,
    patient_id       BIGINT REFERENCES patients(id) ON DELETE SET NULL,
    guest_name       VARCHAR(150),
    guest_phone      VARCHAR(30),
    guest_email      VARCHAR(150),
    doctor_profile_id BIGINT NOT NULL REFERENCES doctor_profiles(id),
    appointment_date DATE NOT NULL,
    appointment_time TIME NOT NULL,
    type             VARCHAR(30) NOT NULL,
    reason           TEXT,
    status           VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    source           VARCHAR(30) NOT NULL,
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by       BIGINT,
    updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by      BIGINT,
    CONSTRAINT chk_appointment_type CHECK (type IN ('CONSULTATION', 'FOLLOW_UP', 'PROCEDURE')),
    CONSTRAINT chk_appointment_status CHECK (status IN ('PENDING', 'CONFIRMED', 'CHECKED_IN', 'COMPLETED', 'CANCELLED', 'RESCHEDULED')),
    CONSTRAINT chk_appointment_source CHECK (source IN ('ONLINE', 'FRONT_DESK')),
    CONSTRAINT chk_appointment_identity CHECK (
        (patient_id IS NOT NULL
            AND guest_name IS NULL AND guest_phone IS NULL AND guest_email IS NULL)
        OR
        (patient_id IS NULL
            AND guest_name IS NOT NULL AND guest_phone IS NOT NULL AND guest_email IS NOT NULL)
    )
);
CREATE INDEX idx_appointments_doctor_date_time ON appointments(doctor_profile_id, appointment_date, appointment_time);
CREATE INDEX idx_appointments_patient_date ON appointments(patient_id, appointment_date);
CREATE UNIQUE INDEX uq_appointment_active_slot
    ON appointments(doctor_profile_id, appointment_date, appointment_time)
    WHERE status NOT IN ('CANCELLED', 'RESCHEDULED');

-- Doctor's admission intent, separate from the actual inpatient stay.
CREATE TABLE admission_requests (
    id                  BIGSERIAL PRIMARY KEY,
    patient_id          BIGINT NOT NULL REFERENCES patients(id),
    requesting_doctor_id BIGINT NOT NULL REFERENCES doctor_profiles(id),
    department_id       BIGINT NOT NULL REFERENCES departments(id),
    reason              TEXT,
    priority            VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    status              VARCHAR(30) NOT NULL DEFAULT 'REQUESTED',
    requested_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    decided_at          TIMESTAMP,
    decided_by_id       BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by          BIGINT,
    updated_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by         BIGINT,
    CONSTRAINT chk_admission_request_priority CHECK (priority IN ('LOW', 'NORMAL', 'HIGH', 'URGENT')),
    CONSTRAINT chk_admission_request_status CHECK (status IN ('REQUESTED', 'APPROVED', 'REJECTED', 'FULFILLED', 'CANCELLED'))
);
CREATE INDEX idx_admission_requests_status ON admission_requests(status);
CREATE INDEX idx_admission_requests_patient ON admission_requests(patient_id);

-- Actual inpatient stay created by admission staff after bed assignment.
CREATE TABLE admissions (
    id                       BIGSERIAL PRIMARY KEY,
    admission_no             VARCHAR(30) NOT NULL UNIQUE,
    patient_id               BIGINT NOT NULL REFERENCES patients(id),
    admission_request_id     BIGINT REFERENCES admission_requests(id),
    attending_doctor_id      BIGINT NOT NULL REFERENCES doctor_profiles(id),
    bed_id                   BIGINT NOT NULL REFERENCES beds(id),
    ward_id                  BIGINT NOT NULL REFERENCES wards(id),
    status                   VARCHAR(30) NOT NULL DEFAULT 'ADMITTED',
    admitted_at              TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    discharged_at            TIMESTAMP,
    discharge_reason         TEXT,
    discharge_authorized_by_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at               TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by               BIGINT,
    updated_at               TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by              BIGINT,
    CONSTRAINT chk_admission_status CHECK (status IN ('ADMITTED', 'DISCHARGED', 'CANCELLED'))
);
CREATE INDEX idx_admissions_patient ON admissions(patient_id);
CREATE INDEX idx_admissions_status ON admissions(status);
CREATE INDEX idx_admissions_request ON admissions(admission_request_id);

CREATE TABLE nurse_assignments (
    id              BIGSERIAL PRIMARY KEY,
    nurse_profile_id BIGINT NOT NULL REFERENCES nurse_profiles(id),
    admission_id    BIGINT NOT NULL REFERENCES admissions(id) ON DELETE CASCADE,
    assigned_by_id  BIGINT NOT NULL REFERENCES users(id),
    shift           VARCHAR(50),
    assigned_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ended_at        TIMESTAMP,
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      BIGINT,
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by     BIGINT
);
CREATE INDEX idx_nurse_assignments_admission_active ON nurse_assignments(admission_id, active);
CREATE INDEX idx_nurse_assignments_nurse_active ON nurse_assignments(nurse_profile_id, active);
