-- The doctor requests the discharge; admission staff finish the checklist and approve it.
CREATE TABLE discharges (
    id                       BIGSERIAL PRIMARY KEY,
    admission_id             BIGINT NOT NULL UNIQUE REFERENCES admissions(id),
    requesting_doctor_id     BIGINT NOT NULL REFERENCES doctor_profiles(id),
    requested_by_id          BIGINT NOT NULL REFERENCES users(id),
    requested_at             TIMESTAMP NOT NULL,
    diagnosis                TEXT NOT NULL,
    instructions             TEXT NOT NULL,
    follow_up                TEXT,
    medication_instructions  TEXT,
    discharge_date           DATE NOT NULL,
    status                   VARCHAR(20) NOT NULL DEFAULT 'REQUESTED',
    summary_done             BOOLEAN NOT NULL DEFAULT FALSE,
    reconciliation_done      BOOLEAN NOT NULL DEFAULT FALSE,
    instructions_done        BOOLEAN NOT NULL DEFAULT FALSE,
    follow_up_done           BOOLEAN NOT NULL DEFAULT FALSE,
    clearance_done           BOOLEAN NOT NULL DEFAULT FALSE,
    approved_by_id           BIGINT REFERENCES users(id),
    approved_at              TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_discharge_status CHECK (status IN ('REQUESTED', 'COMPLETED')),
    CONSTRAINT chk_discharge_approval CHECK (
        status = 'REQUESTED' OR (approved_by_id IS NOT NULL AND approved_at IS NOT NULL)
    )
);
