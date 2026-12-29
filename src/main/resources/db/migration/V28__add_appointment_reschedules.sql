-- How long each appointment takes, so a later change of the doctor's slot length cannot double-book its time.
ALTER TABLE appointments ADD COLUMN duration_minutes INTEGER;
UPDATE appointments a
SET duration_minutes = COALESCE(
        (SELECT s.slot_minutes
         FROM physician_schedules s
                  JOIN physician_schedule_days d ON d.schedule_id = s.id
         WHERE s.doctor_profile_id = a.doctor_profile_id
           AND UPPER(d.day_of_week) = TO_CHAR(a.appointment_date, 'DY')
           AND a.appointment_time >= s.start_time
           AND a.appointment_time < s.end_time
         ORDER BY s.active DESC, s.id
         LIMIT 1), 30);
ALTER TABLE appointments
    ALTER COLUMN duration_minutes SET NOT NULL,
    ADD CONSTRAINT chk_appointment_duration CHECK (duration_minutes > 0);

-- A rescheduled appointment is still active and holds its new time.
DROP INDEX uq_appointment_active_slot;
CREATE UNIQUE INDEX uq_appointment_active_slot
    ON appointments(doctor_profile_id, appointment_date, appointment_time)
    WHERE status <> 'CANCELLED';

-- One row for each time an appointment was moved.
CREATE TABLE appointment_reschedules (
    id                         BIGSERIAL PRIMARY KEY,
    appointment_id             BIGINT      NOT NULL REFERENCES appointments(id) ON DELETE CASCADE,
    previous_doctor_profile_id BIGINT      NOT NULL REFERENCES doctor_profiles(id),
    previous_date              DATE        NOT NULL,
    previous_time              TIME        NOT NULL,
    new_doctor_profile_id      BIGINT      NOT NULL REFERENCES doctor_profiles(id),
    new_date                   DATE        NOT NULL,
    new_time                   TIME        NOT NULL,
    reason                     VARCHAR(30) NOT NULL,
    note                       VARCHAR(500),
    rescheduled_by_id          BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at                 TIMESTAMP   NOT NULL,
    created_by                 BIGINT,
    updated_at                 TIMESTAMP   NOT NULL,
    modified_by                BIGINT,
    CONSTRAINT chk_reschedule_reason CHECK (reason IN ('PATIENT_REQUEST', 'DOCTOR_UNAVAILABLE', 'SCHEDULE_CONFLICT', 'OTHER')),
    CONSTRAINT chk_reschedule_note CHECK (reason <> 'OTHER' OR note IS NOT NULL)
);
CREATE INDEX idx_appointment_reschedules_appointment ON appointment_reschedules(appointment_id);
