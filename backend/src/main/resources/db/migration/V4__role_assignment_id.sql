-- Role assignments become a resource (INC-01c3): /roleAssignment/{id} shares and unshares boards.
-- Each assignment gets its own id and the time it was made. The four columns that say what is
-- assigned stay unique, so assigning the same role twice still keeps one row.

ALTER TABLE role_assignment ADD COLUMN id TEXT;
ALTER TABLE role_assignment ADD COLUMN created TIMESTAMPTZ NOT NULL DEFAULT now();

-- Rows from before this migration (the demo users' organization roles) get an id here.
UPDATE role_assignment SET id = gen_random_uuid()::text WHERE id IS NULL;

ALTER TABLE role_assignment ALTER COLUMN id SET NOT NULL;
ALTER TABLE role_assignment DROP CONSTRAINT role_assignment_pkey;
ALTER TABLE role_assignment ADD CONSTRAINT role_assignment_pkey PRIMARY KEY (id);
ALTER TABLE role_assignment ADD CONSTRAINT role_assignment_what UNIQUE (user_id, role_id, scope_type, scope_id);
