-- TRUE while an account still has the default password. The person can do nothing else until they choose their own.
-- Accounts that already have the default password are marked at their next sign-in.
ALTER TABLE users ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;
