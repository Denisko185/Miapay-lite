-- The phone number (E.164) becomes the identity of an operator account: the operator no longer knows our users.
-- Done in three steps (add, backfill, tighten) because rows may already exist in a local database.

ALTER TABLE users ADD COLUMN phone_number VARCHAR(20);

-- Placeholder for users that existed before this migration only: unique, derived from the id, not a real number.
UPDATE users SET phone_number = 'L' || substr(replace(id::text, '-', ''), 1, 18);

ALTER TABLE users ALTER COLUMN phone_number SET NOT NULL;
-- Named on purpose: AuthService recognizes this name to tell a phone conflict from an email conflict.
ALTER TABLE users ADD CONSTRAINT uq_users_phone_number UNIQUE (phone_number);

ALTER TABLE operator_accounts ADD COLUMN phone_number VARCHAR(20);

UPDATE operator_accounts a
SET phone_number = u.phone_number
FROM users u
WHERE u.id = a.user_id;

ALTER TABLE operator_accounts ALTER COLUMN phone_number SET NOT NULL;
ALTER TABLE operator_accounts ADD CONSTRAINT uq_operator_accounts_phone_number UNIQUE (phone_number);

-- Also drops the foreign key to users and the unique constraint that were on this column.
ALTER TABLE operator_accounts DROP COLUMN user_id;
