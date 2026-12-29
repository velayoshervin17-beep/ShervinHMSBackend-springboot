-- A nurse can record a task long after doing it, so the time it was done is kept apart from the time it was entered.
-- Records made before this do not say when the task was done.
ALTER TABLE nursing_task_records ADD COLUMN performed_at TIMESTAMP;

-- Due times that passed and that nobody recorded yet. nursing_tasks.due_at is the time after these.
CREATE TABLE nursing_task_open_times (
    id              BIGSERIAL PRIMARY KEY,
    nursing_task_id BIGINT NOT NULL REFERENCES nursing_tasks(id),
    due_at          TIMESTAMP NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT,
    CONSTRAINT uq_nursing_task_open_time UNIQUE (nursing_task_id, due_at)
);

-- Tasks that are already late start with the one time the screens showed until now, not with every time since then.
INSERT INTO nursing_task_open_times (nursing_task_id, due_at)
SELECT id, due_at
FROM nursing_tasks
WHERE status = 'ACTIVE' AND repeat_hours IS NOT NULL AND due_at <= LOCALTIMESTAMP;

UPDATE nursing_tasks
SET due_at = due_at + make_interval(hours => repeat_hours
        * (FLOOR(EXTRACT(EPOCH FROM (LOCALTIMESTAMP - due_at)) / 3600 / repeat_hours)::INTEGER + 1))
WHERE status = 'ACTIVE' AND repeat_hours IS NOT NULL AND due_at <= LOCALTIMESTAMP;
