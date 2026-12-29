-- A nursing task belongs to the admission. The nurses assigned to the patient for the shift do it, so it no longer names a nurse.
-- A task can repeat, be put on hold and be discontinued. Every time it is done, or could not be done, is kept as a record.
ALTER TABLE treatment_plan_items ADD COLUMN start_time TIME;

ALTER TABLE nursing_tasks
    ADD COLUMN repeat_hours INTEGER,
    ADD COLUMN ends_on DATE,
    ADD COLUMN status_reason VARCHAR(500),
    ADD COLUMN treatment_plan_item_id BIGINT UNIQUE REFERENCES treatment_plan_items(id),
    ALTER COLUMN task TYPE VARCHAR(500);

CREATE TABLE nursing_task_records (
    id              BIGSERIAL PRIMARY KEY,
    nursing_task_id BIGINT NOT NULL REFERENCES nursing_tasks(id),
    due_at          TIMESTAMP NOT NULL,
    done            BOOLEAN NOT NULL,
    notes           TEXT,
    recorded_at     TIMESTAMP NOT NULL,
    recorded_by_id  BIGINT REFERENCES users(id),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT
);
CREATE INDEX idx_nursing_task_records_task ON nursing_task_records(nursing_task_id, id);

-- Tasks that were completed before keep who did them and when.
INSERT INTO nursing_task_records (nursing_task_id, due_at, done, notes, recorded_at, recorded_by_id, created_by, modified_by)
SELECT id, due_at, TRUE, notes, COALESCE(completed_at, updated_at), completed_by_id, completed_by_id, completed_by_id
FROM nursing_tasks
WHERE status = 'COMPLETED';

UPDATE nursing_tasks SET notes = NULL WHERE status = 'COMPLETED';
UPDATE nursing_tasks
SET repeat_hours = CASE frequency WHEN 'Every 4 hours' THEN 4 WHEN 'Every 8 hours' THEN 8 WHEN 'Every shift' THEN 8 WHEN 'Daily' THEN 24 END;

ALTER TABLE nursing_tasks DROP CONSTRAINT chk_nursing_task_status;
UPDATE nursing_tasks
SET status = CASE status WHEN 'COMPLETED' THEN 'COMPLETED' WHEN 'CANCELLED' THEN 'DISCONTINUED' ELSE 'ACTIVE' END;
ALTER TABLE nursing_tasks
    ALTER COLUMN status SET DEFAULT 'ACTIVE',
    ADD CONSTRAINT chk_nursing_task_status CHECK (status IN ('ACTIVE', 'ON_HOLD', 'COMPLETED', 'DISCONTINUED')),
    ADD CONSTRAINT chk_nursing_task_repeat CHECK (repeat_hours > 0),
    DROP COLUMN nurse_profile_id,
    DROP COLUMN completed_at,
    DROP COLUMN completed_by_id;

-- Sample data: the vital signs task was written next to the same order, so they are linked instead of becoming two tasks.
UPDATE nursing_tasks t
SET treatment_plan_item_id = i.id
FROM treatment_plan_items i
WHERE i.admission_id = t.admission_id AND i.category = 'MONITORING' AND i.description = 'Vital signs' AND i.status = 'ACTIVE'
  AND t.task = 'Record vital signs' AND t.status = 'ACTIVE' AND i.frequency = t.frequency
  AND NOT EXISTS (SELECT 1 FROM treatment_plan_items o WHERE o.admission_id = i.admission_id AND o.id <> i.id AND o.description = i.description)
  AND NOT EXISTS (SELECT 1 FROM nursing_tasks o WHERE o.admission_id = t.admission_id AND o.id <> t.id AND o.task = t.task);

ALTER TABLE care_activities DROP CONSTRAINT chk_care_activity_status;
ALTER TABLE care_activities ADD CONSTRAINT chk_care_activity_status
    CHECK (status IN ('COMPLETED', 'NOT_DONE', 'NOT_GIVEN', 'REFUSED', 'HELD', 'DELAYED'));
