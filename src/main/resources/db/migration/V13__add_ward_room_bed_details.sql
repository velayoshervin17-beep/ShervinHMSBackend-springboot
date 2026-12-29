-- Wards, rooms and beds. "Occupied" is not stored: a bed is occupied while it has an ADMITTED admission.
ALTER TABLE wards ADD COLUMN name VARCHAR(100);
ALTER TABLE wards ADD COLUMN floor VARCHAR(30);
ALTER TABLE wards ADD COLUMN type VARCHAR(50);
ALTER TABLE wards ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;
UPDATE wards SET name = 'Ward ' || id;
ALTER TABLE wards ALTER COLUMN name SET NOT NULL;
CREATE UNIQUE INDEX uq_wards_name ON wards(LOWER(name));

CREATE TABLE rooms (
    id          BIGSERIAL PRIMARY KEY,
    ward_id     BIGINT NOT NULL REFERENCES wards(id),
    number      VARCHAR(20) NOT NULL,
    type        VARCHAR(50),
    active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  BIGINT,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modified_by BIGINT
);
CREATE UNIQUE INDEX uq_rooms_ward_number ON rooms(ward_id, LOWER(number));

ALTER TABLE beds ADD COLUMN room_id BIGINT REFERENCES rooms(id);
ALTER TABLE beds ADD COLUMN number VARCHAR(20);
ALTER TABLE beds ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE';
ALTER TABLE beds ADD CONSTRAINT chk_beds_status CHECK (status IN ('AVAILABLE', 'CLEANING', 'MAINTENANCE'));

-- Beds that already exist get a placeholder room in the ward of their latest admission, or in a placeholder ward.
CREATE TEMPORARY TABLE bed_wards ON COMMIT DROP AS
SELECT b.id AS bed_id,
       (SELECT a.ward_id FROM admissions a WHERE a.bed_id = b.id
        ORDER BY (a.status = 'ADMITTED') DESC, a.admitted_at DESC, a.id DESC LIMIT 1) AS ward_id
FROM beds b;
INSERT INTO wards (name)
SELECT 'Unassigned beds' WHERE EXISTS (SELECT 1 FROM bed_wards WHERE ward_id IS NULL);
UPDATE bed_wards SET ward_id = (SELECT id FROM wards WHERE name = 'Unassigned beds') WHERE ward_id IS NULL;
INSERT INTO rooms (ward_id, number) SELECT DISTINCT ward_id, 'Unassigned' FROM bed_wards;
UPDATE beds b
SET room_id = r.id, number = 'Bed ' || b.id
FROM bed_wards w
JOIN rooms r ON r.ward_id = w.ward_id
WHERE w.bed_id = b.id;

ALTER TABLE beds ALTER COLUMN room_id SET NOT NULL;
ALTER TABLE beds ALTER COLUMN number SET NOT NULL;
CREATE UNIQUE INDEX uq_beds_room_number ON beds(room_id, LOWER(number));
