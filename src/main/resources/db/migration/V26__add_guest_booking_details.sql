-- Guests book online without signing in. Their name is kept in parts, and the front desk uses the other details at check-in.
ALTER TABLE appointments
    ADD COLUMN guest_first_name          VARCHAR(150),
    ADD COLUMN guest_middle_name         VARCHAR(100),
    ADD COLUMN guest_last_name           VARCHAR(150),
    ADD COLUMN guest_birth_date          DATE,
    ADD COLUMN guest_sex                 VARCHAR(10),
    ADD COLUMN guest_address             VARCHAR(255),
    ADD COLUMN guest_visited_before      VARCHAR(10),
    ADD COLUMN guest_blood_type          VARCHAR(10),
    -- What the guest typed. It is not checked and not linked to a patient record.
    ADD COLUMN guest_patient_id_provided VARCHAR(50),
    ADD COLUMN additional_notes          TEXT;

ALTER TABLE appointments DROP CONSTRAINT chk_appointment_identity;

-- Existing guests: the last word is the last name, together with words such as "dela" before it. The rest is the first name.
-- A name of one word becomes the first name, with "-" as the last name.
UPDATE appointments
SET guest_first_name = COALESCE(
        substring(btrim(guest_name) FROM '(?i)^(.+?)\s+(?:(?:de|del|dela|delos|la|las|los|san|santa|sta\.|van|von)\s+)*\S+$'),
        btrim(guest_name)),
    guest_last_name = COALESCE(
        substring(btrim(guest_name) FROM '(?i)^.+?\s+((?:(?:de|del|dela|delos|la|las|los|san|santa|sta\.|van|von)\s+)*\S+)$'),
        '-')
WHERE guest_name IS NOT NULL;

ALTER TABLE appointments DROP COLUMN guest_name;

-- An appointment made by staff has a patient and no guest details. An online booking has guest details, and also a patient
-- once staff link it to a record. Birth date, sex and the visit question are checked by the backend only, because earlier
-- guests were not asked for them.
ALTER TABLE appointments
    ADD CONSTRAINT chk_appointment_identity CHECK (
        (patient_id IS NOT NULL
            AND guest_first_name IS NULL AND guest_middle_name IS NULL AND guest_last_name IS NULL
            AND guest_phone IS NULL AND guest_email IS NULL AND guest_birth_date IS NULL AND guest_sex IS NULL
            AND guest_address IS NULL AND guest_blood_type IS NULL AND guest_visited_before IS NULL
            AND guest_patient_id_provided IS NULL)
        OR
        (guest_first_name IS NOT NULL AND guest_last_name IS NOT NULL
            AND guest_phone IS NOT NULL AND guest_email IS NOT NULL)
    ),
    ADD CONSTRAINT chk_appointment_guest_sex CHECK (guest_sex IN ('FEMALE', 'MALE')),
    ADD CONSTRAINT chk_appointment_guest_visited_before CHECK (guest_visited_before IN ('YES', 'NO', 'NOT_SURE'));

-- Names and phone numbers in one form, to find the patient record of a guest. MatchKeys.java writes the same forms.
ALTER TABLE patients
    ADD COLUMN match_name TEXT GENERATED ALWAYS AS (
        btrim(regexp_replace(lower(translate(first_name || ' ' || last_name,
            'ÁÀÂÄÃÅáàâäãåÉÈÊËéèêëÍÌÎÏíìîïÓÒÔÖÕóòôöõÚÙÛÜúùûüÑñÇç',
            'AAAAAAaaaaaaEEEEeeeeIIIIiiiiOOOOOoooooUUUUuuuuNnCc')), '\s+', ' ', 'g'))) STORED,
    ADD COLUMN match_phone TEXT GENERATED ALWAYS AS (
        regexp_replace(regexp_replace(phone, '[^0-9]', '', 'g'), '^(00)?(63)?0?', '')) STORED;
CREATE INDEX idx_patients_match_name ON patients(match_name);
CREATE INDEX idx_patients_match_phone ON patients(match_phone);
CREATE INDEX IF NOT EXISTS idx_patients_date_of_birth ON patients(date_of_birth);
