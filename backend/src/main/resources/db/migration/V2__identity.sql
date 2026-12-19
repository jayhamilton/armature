-- Identity (ADR-0011, INC-01c): organizations as tenants, the people who sign in, and the
-- organization and owner of every board.

CREATE TABLE organization (
    id   TEXT PRIMARY KEY,
    name TEXT NOT NULL
);

-- Boards that existed before identity belong here (SPEC-INC-01c, decision 5).
INSERT INTO organization (id, name) VALUES ('default', 'Default');

CREATE TABLE user_account (
    id              TEXT        PRIMARY KEY,
    organization_id TEXT        NOT NULL REFERENCES organization (id),
    email           TEXT        NOT NULL,
    display_name    TEXT        NOT NULL,
    -- A DelegatingPasswordEncoder value, for example {bcrypt}$2a$10$...; never the password itself.
    password_hash   TEXT        NOT NULL,
    enabled         BOOLEAN     NOT NULL DEFAULT TRUE,
    creation_date   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX user_account_email ON user_account (lower(email));

-- Every board belongs to one organization; existing boards go to Default. The owner is the person
-- who created the board, unknown (null) for boards that existed before identity.
ALTER TABLE board ADD COLUMN organization_id TEXT NOT NULL DEFAULT 'default' REFERENCES organization (id);
ALTER TABLE board ALTER COLUMN organization_id DROP DEFAULT;
ALTER TABLE board ADD COLUMN owner_id TEXT REFERENCES user_account (id);

CREATE INDEX board_organization ON board (organization_id, seq);
