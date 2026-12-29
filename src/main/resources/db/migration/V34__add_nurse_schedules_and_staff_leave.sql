-- The weekly shifts of a nurse. A change ends the old schedule and starts a new one, so past weeks stay as they were.
CREATE TABLE nurse_schedules (
    id               BIGSERIAL PRIMARY KEY,
    nurse_profile_id BIGINT    NOT NULL REFERENCES nurse_profiles(id),
    ward_id          BIGINT    NOT NULL REFERENCES wards(id),
    starts_on        DATE      NOT NULL,
    ends_on          DATE,
    created_at       TIMESTAMP NOT NULL,
    created_by       BIGINT,
    updated_at       TIMESTAMP NOT NULL,
    modified_by      BIGINT,
    CONSTRAINT chk_nurse_schedule_dates CHECK (ends_on IS NULL OR ends_on >= starts_on),
    CONSTRAINT uq_nurse_schedule_start UNIQUE (nurse_profile_id, starts_on)
);

-- One shift a day. A day without a row is a day off.
CREATE TABLE nurse_schedule_days (
    schedule_id BIGINT     NOT NULL REFERENCES nurse_schedules(id) ON DELETE CASCADE,
    day_of_week VARCHAR(3) NOT NULL,
    shift       VARCHAR(2) NOT NULL,
    PRIMARY KEY (schedule_id, day_of_week),
    CONSTRAINT chk_nurse_schedule_day CHECK (day_of_week IN ('MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN')),
    CONSTRAINT chk_nurse_schedule_shift CHECK (shift IN ('AM', 'PM', 'NT'))
);

-- A single day that differs from the weekly schedule. No shift means a day off.
CREATE TABLE nurse_schedule_changes (
    id               BIGSERIAL PRIMARY KEY,
    nurse_profile_id BIGINT    NOT NULL REFERENCES nurse_profiles(id),
    work_date        DATE      NOT NULL,
    ward_id          BIGINT REFERENCES wards(id),
    shift            VARCHAR(2),
    created_at       TIMESTAMP NOT NULL,
    created_by       BIGINT,
    updated_at       TIMESTAMP NOT NULL,
    modified_by      BIGINT,
    CONSTRAINT uq_nurse_schedule_change UNIQUE (nurse_profile_id, work_date),
    CONSTRAINT chk_nurse_schedule_change CHECK ((shift IS NULL AND ward_id IS NULL)
        OR (shift IN ('AM', 'PM', 'NT') AND ward_id IS NOT NULL))
);

-- Days a doctor or a nurse is away. A night shift belongs to the day it starts.
CREATE TABLE staff_absences (
    id          BIGSERIAL PRIMARY KEY,
    employee_id BIGINT      NOT NULL REFERENCES employees(id),
    type        VARCHAR(30) NOT NULL,
    first_day   DATE        NOT NULL,
    last_day    DATE        NOT NULL,
    note        VARCHAR(500),
    status      VARCHAR(20) NOT NULL,
    created_at  TIMESTAMP   NOT NULL,
    created_by  BIGINT,
    updated_at  TIMESTAMP   NOT NULL,
    modified_by BIGINT,
    CONSTRAINT chk_staff_absence_type CHECK (type IN ('APPROVED_LEAVE', 'EMERGENCY')),
    CONSTRAINT chk_staff_absence_status CHECK (status IN ('ACTIVE', 'CANCELLED')),
    CONSTRAINT chk_staff_absence_dates CHECK (last_day >= first_day)
);
CREATE INDEX idx_staff_absences_employee ON staff_absences(employee_id, status, last_day);

-- A nurse who takes a patient for one shift. Without an assignment, nobody is assigned for that shift.
CREATE TABLE nurse_covers (
    id               BIGSERIAL PRIMARY KEY,
    admission_id     BIGINT     NOT NULL REFERENCES admissions(id) ON DELETE CASCADE,
    assignment_id    BIGINT REFERENCES nurse_assignments(id) ON DELETE CASCADE,
    nurse_profile_id BIGINT     NOT NULL REFERENCES nurse_profiles(id),
    cover_date       DATE       NOT NULL,
    shift            VARCHAR(2) NOT NULL,
    absence_id       BIGINT REFERENCES staff_absences(id) ON DELETE SET NULL,
    active           BOOLEAN    NOT NULL,
    created_at       TIMESTAMP  NOT NULL,
    created_by       BIGINT,
    updated_at       TIMESTAMP  NOT NULL,
    modified_by      BIGINT,
    CONSTRAINT chk_nurse_cover_shift CHECK (shift IN ('AM', 'PM', 'NT'))
);
CREATE UNIQUE INDEX uq_nurse_cover_active
    ON nurse_covers(admission_id, cover_date, shift, COALESCE(assignment_id, 0))
    WHERE active;
CREATE INDEX idx_nurse_covers_nurse ON nurse_covers(nurse_profile_id, cover_date);

-- The first day the nurse has the patient. Empty means from the time they were assigned.
ALTER TABLE nurse_assignments ADD COLUMN starts_on DATE;
