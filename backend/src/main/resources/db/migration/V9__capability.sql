-- Capabilities (SPEC-INC-06, 06a): services described by a manifest, registered by a Capability Admin. They
-- belong to the platform, not to an organization. The manifest is kept exactly as registered; settings hold
-- only the values an administrator changed.

CREATE TABLE capability (
    id            TEXT        PRIMARY KEY,
    manifest      JSONB       NOT NULL,
    state         TEXT        NOT NULL,
    -- The problem the last activation met (type, title, detail), while FAILED.
    failure       JSONB,
    configuration JSONB       NOT NULL DEFAULT '{}'::jsonb,
    -- Counts changes; saves compare and set on it.
    version       BIGINT      NOT NULL,
    registered_at TIMESTAMPTZ NOT NULL,
    last_update   TIMESTAMPTZ NOT NULL
);
