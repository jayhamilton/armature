-- Answers (SPEC-INC-05, 05a): what the assistant answered with data. The gadget and the data vary in
-- shape, so they are JSON. Answers never change once kept.

CREATE TABLE answer (
    id              TEXT        PRIMARY KEY,
    organization_id TEXT        NOT NULL,
    author_id       TEXT        NOT NULL,
    question        TEXT        NOT NULL,
    gadget          JSONB       NOT NULL,
    value           JSONB       NOT NULL,
    answered_at     TIMESTAMPTZ NOT NULL
);

CREATE INDEX answer_author ON answer (organization_id, author_id, answered_at DESC);
