-- What the doctor asks for, and the bed held for an approved request.
ALTER TABLE admission_requests ADD COLUMN provisional_diagnosis TEXT;
ALTER TABLE admission_requests ADD COLUMN requested_ward_id BIGINT REFERENCES wards(id);
ALTER TABLE admission_requests ADD COLUMN level_of_care VARCHAR(30);
ALTER TABLE admission_requests ADD COLUMN instructions TEXT;
ALTER TABLE admission_requests ADD COLUMN reserved_bed_id BIGINT REFERENCES beds(id);
ALTER TABLE admission_requests ADD CONSTRAINT chk_admission_request_level_of_care
    CHECK (level_of_care IN ('GENERAL', 'CLOSE_MONITORING', 'ISOLATION', 'INTENSIVE_CARE'));
ALTER TABLE admission_requests ADD CONSTRAINT chk_admission_request_reserved_bed
    CHECK (reserved_bed_id IS NULL OR status = 'APPROVED');
CREATE UNIQUE INDEX uq_admission_request_reserved_bed ON admission_requests(reserved_bed_id)
    WHERE reserved_bed_id IS NOT NULL;

ALTER TABLE admissions ADD COLUMN department_id BIGINT REFERENCES departments(id);
ALTER TABLE admissions ADD COLUMN type VARCHAR(20);
ALTER TABLE admissions ADD COLUMN reason TEXT;
ALTER TABLE admissions ADD COLUMN provisional_diagnosis TEXT;
ALTER TABLE admissions ADD COLUMN instructions TEXT;
ALTER TABLE admissions ADD CONSTRAINT chk_admission_type CHECK (type IN ('EMERGENCY', 'ELECTIVE', 'TRANSFER_IN'));
UPDATE admissions a
SET department_id = r.department_id, reason = r.reason
FROM admission_requests r
WHERE r.id = a.admission_request_id;

-- Every bed an admission used. The row without ended_at is the current bed.
CREATE TABLE bed_assignments (
    id             BIGSERIAL PRIMARY KEY,
    admission_id   BIGINT NOT NULL REFERENCES admissions(id),
    bed_id         BIGINT NOT NULL REFERENCES beds(id),
    started_at     TIMESTAMP NOT NULL,
    ended_at       TIMESTAMP,
    reason         TEXT,
    assigned_by_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by     BIGINT,
    updated_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by    BIGINT
);
CREATE INDEX idx_bed_assignments_admission ON bed_assignments(admission_id);
CREATE UNIQUE INDEX uq_bed_assignment_current ON bed_assignments(admission_id) WHERE ended_at IS NULL;
INSERT INTO bed_assignments (admission_id, bed_id, started_at, ended_at)
SELECT id, bed_id, admitted_at,
       CASE WHEN status = 'ADMITTED' THEN NULL ELSE COALESCE(discharged_at, updated_at) END
FROM admissions;
