-- Someone can enter a task that another nurse did. Empty means that the person who entered it also did it.
ALTER TABLE nursing_task_records ADD COLUMN nurse_profile_id BIGINT REFERENCES nurse_profiles(id);
