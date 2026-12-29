-- Why, when and by whom an appointment was cancelled. Appointments cancelled before this have no reason.
ALTER TABLE appointments
    ADD COLUMN cancellation_reason VARCHAR(30),
    ADD COLUMN cancellation_note   VARCHAR(500),
    ADD COLUMN cancelled_at        TIMESTAMP,
    ADD COLUMN cancelled_by_id     BIGINT REFERENCES users(id);

ALTER TABLE appointments
    ADD CONSTRAINT chk_appointment_cancellation_reason CHECK (cancellation_reason IN
        ('PATIENT_REQUEST', 'DOCTOR_UNAVAILABLE', 'PATIENT_NOT_REACHED', 'BOOKED_BY_MISTAKE', 'OTHER')),
    ADD CONSTRAINT chk_appointment_cancellation CHECK (
        (cancellation_reason IS NULL AND cancellation_note IS NULL AND cancelled_at IS NULL AND cancelled_by_id IS NULL)
        OR (status = 'CANCELLED' AND cancellation_reason IS NOT NULL AND cancelled_at IS NOT NULL
            AND (cancellation_reason <> 'OTHER' OR cancellation_note IS NOT NULL)));
