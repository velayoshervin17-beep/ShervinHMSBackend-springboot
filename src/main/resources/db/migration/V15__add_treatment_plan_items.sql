-- Orders and activities under the doctor's treatment plan. They belong to the admission, so a new plan version keeps them.
CREATE TABLE treatment_plan_items (
    id           BIGSERIAL PRIMARY KEY,
    admission_id BIGINT NOT NULL REFERENCES admissions(id),
    category     VARCHAR(20) NOT NULL,
    description  VARCHAR(500) NOT NULL,
    instructions TEXT,
    frequency    VARCHAR(100),
    start_date   DATE NOT NULL,
    end_date     DATE,
    responsible  VARCHAR(150),
    status       VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT chk_treatment_plan_item_category CHECK (category IN ('MEDICATION', 'LABORATORY', 'IMAGING', 'PROCEDURE',
        'DIET', 'ACTIVITY', 'MONITORING', 'NURSING_CARE', 'FOLLOW_UP')),
    CONSTRAINT chk_treatment_plan_item_status CHECK (status IN ('ACTIVE', 'ON_HOLD', 'COMPLETED', 'DISCONTINUED')),
    CONSTRAINT chk_treatment_plan_item_dates CHECK (end_date IS NULL OR end_date >= start_date)
);
CREATE INDEX idx_treatment_plan_items_admission ON treatment_plan_items(admission_id, id);
