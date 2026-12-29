-- Staff no longer approve a request. They assign a bed and admit the patient, so an approved request is simply open again.
-- It keeps its bed. Who approved it, and when, stays in the audit log.
ALTER TABLE admission_requests DROP CONSTRAINT chk_admission_request_reserved_bed;
UPDATE admission_requests SET status = 'REQUESTED' WHERE status = 'APPROVED';
ALTER TABLE admission_requests ADD CONSTRAINT chk_admission_request_reserved_bed
    CHECK (reserved_bed_id IS NULL OR status = 'REQUESTED');
ALTER TABLE admission_requests DROP CONSTRAINT chk_admission_request_status;
ALTER TABLE admission_requests ADD CONSTRAINT chk_admission_request_status
    CHECK (status IN ('REQUESTED', 'REJECTED', 'FULFILLED', 'CANCELLED'));
