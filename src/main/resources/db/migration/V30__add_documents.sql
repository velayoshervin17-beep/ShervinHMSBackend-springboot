-- Photos, ID pictures and documents. The files are in the storage service; this table says whose they are and where.
CREATE TABLE documents (
    id                 UUID PRIMARY KEY,
    patient_id         BIGINT REFERENCES patients(id),
    employee_id        BIGINT REFERENCES employees(id),
    admission_id       BIGINT REFERENCES admissions(id),
    document_type      VARCHAR(40)  NOT NULL,
    bucket             VARCHAR(100) NOT NULL,
    path               VARCHAR(200) NOT NULL UNIQUE,
    original_file_name VARCHAR(255) NOT NULL,
    content_type       VARCHAR(100) NOT NULL,
    size_bytes         BIGINT       NOT NULL CHECK (size_bytes > 0),
    status             VARCHAR(20)  NOT NULL,
    upload_batch_id    UUID         NOT NULL,
    -- Set when the clean-up has taken the file out of the storage service.
    object_removed_at  TIMESTAMP,
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by         BIGINT,
    updated_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by        BIGINT,
    CONSTRAINT chk_documents_one_owner CHECK (num_nonnulls(patient_id, employee_id) = 1),
    CONSTRAINT chk_documents_admission CHECK (admission_id IS NULL OR patient_id IS NOT NULL),
    CONSTRAINT chk_documents_status CHECK (status IN ('PENDING_UPLOAD', 'ACTIVE', 'FAILED', 'DELETED')),
    CONSTRAINT chk_documents_type CHECK (
        (patient_id IS NOT NULL AND document_type IN ('PATIENT_PHOTO', 'PATIENT_ID', 'LAB_RESULT', 'IMAGING',
            'CONSENT_FORM', 'REFERRAL_LETTER', 'INSURANCE_FORM', 'MEDICAL_OTHER'))
        OR (employee_id IS NOT NULL AND document_type IN ('EMPLOYEE_PHOTO', 'LICENSE', 'CONTRACT', 'CERTIFICATE', 'EMPLOYEE_OTHER')))
);

CREATE INDEX idx_documents_patient ON documents (patient_id, status);
CREATE INDEX idx_documents_employee ON documents (employee_id, status);
CREATE INDEX idx_documents_batch ON documents (upload_batch_id);
CREATE INDEX idx_documents_to_clean_up ON documents (created_at) WHERE object_removed_at IS NULL AND status <> 'ACTIVE';

-- One photo at a time. The one before it is kept as DELETED.
CREATE UNIQUE INDEX uq_documents_patient_photo ON documents (patient_id)
    WHERE document_type = 'PATIENT_PHOTO' AND status = 'ACTIVE';
CREATE UNIQUE INDEX uq_documents_employee_photo ON documents (employee_id)
    WHERE document_type = 'EMPLOYEE_PHOTO' AND status = 'ACTIVE';
