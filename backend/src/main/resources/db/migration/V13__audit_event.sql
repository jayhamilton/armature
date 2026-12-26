-- The audit trail (SPEC-INC-10, 10a): who asked for what, for which organization, and how it ended. Append only:
-- Armature inserts and reads, never updates or deletes. organization_id is null when nobody known was signed in.

CREATE TABLE audit_event (
    id              TEXT        PRIMARY KEY,
    -- Insertion order, so entries in the same instant keep their order.
    seq             BIGINT      GENERATED ALWAYS AS IDENTITY UNIQUE,
    occurred_at     TIMESTAMPTZ NOT NULL,
    organization_id TEXT,
    actor_id        TEXT,
    actor_name      TEXT,
    peer            TEXT,
    action          TEXT        NOT NULL,
    outcome         TEXT        NOT NULL CHECK (outcome IN ('succeeded', 'refused', 'failed')),
    resource_type   TEXT,
    resource_id     TEXT,
    detail          TEXT
);

CREATE INDEX audit_event_organization ON audit_event (organization_id, occurred_at DESC);
