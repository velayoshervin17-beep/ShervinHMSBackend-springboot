-- A bed holds one active admission, and a patient has one active admission.
-- Nothing is changed when existing rows break the rule: discharge or cancel the extra admissions, then start again.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM admissions WHERE status = 'ADMITTED' GROUP BY bed_id HAVING COUNT(*) > 1) THEN
        RAISE EXCEPTION 'Some beds have more than one active admission. Keep one ADMITTED admission per bed, then start again.';
    END IF;
    IF EXISTS (SELECT 1 FROM admissions WHERE status = 'ADMITTED' GROUP BY patient_id HAVING COUNT(*) > 1) THEN
        RAISE EXCEPTION 'Some patients have more than one active admission. Keep one ADMITTED admission per patient, then start again.';
    END IF;
END $$;

CREATE UNIQUE INDEX uq_admission_active_bed ON admissions(bed_id) WHERE status = 'ADMITTED';
CREATE UNIQUE INDEX uq_admission_active_patient ON admissions(patient_id) WHERE status = 'ADMITTED';
