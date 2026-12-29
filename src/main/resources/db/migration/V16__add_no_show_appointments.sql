-- A patient who did not come. The slot stays taken, because its time has passed.
ALTER TABLE appointments DROP CONSTRAINT chk_appointment_status;
ALTER TABLE appointments ADD CONSTRAINT chk_appointment_status
    CHECK (status IN ('PENDING', 'CONFIRMED', 'CHECKED_IN', 'COMPLETED', 'CANCELLED', 'RESCHEDULED', 'NO_SHOW'));
CREATE INDEX idx_appointments_date_time ON appointments(appointment_date, appointment_time);
