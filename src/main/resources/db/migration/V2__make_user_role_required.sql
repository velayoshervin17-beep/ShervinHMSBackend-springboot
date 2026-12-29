-- Enforce required role assignment for users (1 role per user)

UPDATE users
SET role_id = (SELECT id FROM roles WHERE name = 'SUPER_ADMIN' LIMIT 1)
WHERE role_id IS NULL
  AND EXISTS (SELECT 1 FROM roles WHERE name = 'SUPER_ADMIN');

ALTER TABLE users
    ALTER COLUMN role_id SET NOT NULL;
