-- Bring your own data (SPEC-INC-14, 14c): what connects an organization to its own services. Endpoints that come with a
-- capability are not here; its manifest keeps them.

CREATE TABLE endpoint (
    id               TEXT        PRIMARY KEY,
    organization_id  TEXT        NOT NULL,
    name             TEXT        NOT NULL,
    address          TEXT        NOT NULL,
    description      TEXT        NOT NULL,
    tags             JSONB       NOT NULL,
    auth_type        TEXT        NOT NULL,
    auth_header_name TEXT,
    credential_user  TEXT,
    -- The key or password, encrypted by the application (CredentialCipher) with a key that is not in the database.
    credential       TEXT,
    last_update      TIMESTAMPTZ NOT NULL
);

CREATE INDEX endpoint_organization ON endpoint (organization_id);

CREATE TABLE dataset (
    id              TEXT        PRIMARY KEY,
    organization_id TEXT        NOT NULL,
    owner_id        TEXT        NOT NULL,
    -- Everything its maker chose, the endpoint included. No foreign key: the endpoint may be a capability's.
    definition      JSONB       NOT NULL,
    last_update     TIMESTAMPTZ NOT NULL
);

CREATE INDEX dataset_organization ON dataset (organization_id);

CREATE TABLE approved_host (
    organization_id TEXT        NOT NULL,
    host            TEXT        NOT NULL,
    approved_by     TEXT        NOT NULL,
    approved_at     TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (organization_id, host)
);

-- The tenant rule, as V14 gives it to boards.
ALTER TABLE endpoint ENABLE ROW LEVEL SECURITY;
ALTER TABLE endpoint FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON endpoint USING (armature_tenant_allows(organization_id));

ALTER TABLE dataset ENABLE ROW LEVEL SECURITY;
ALTER TABLE dataset FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON dataset USING (armature_tenant_allows(organization_id));

ALTER TABLE approved_host ENABLE ROW LEVEL SECURITY;
ALTER TABLE approved_host FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON approved_host USING (armature_tenant_allows(organization_id));
