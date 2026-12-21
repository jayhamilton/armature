-- Board compositions (SPEC-INC-03, 03a): a whole board proposed, its diff, and where it stands.
-- The proposal, the diff, and the board as it was before the apply vary in shape, so they are JSON.

CREATE TABLE board_composition (
    id              TEXT        PRIMARY KEY,
    organization_id TEXT        NOT NULL,
    author_id       TEXT        NOT NULL,
    -- The board it changes, or the id the new board takes when applied; not a foreign key, because the
    -- board may not exist yet, or may be gone.
    board_id        TEXT        NOT NULL,
    new_board       BOOLEAN     NOT NULL,
    base_version    BIGINT      NOT NULL,
    proposal        JSONB       NOT NULL,
    changes         JSONB       NOT NULL,
    state           TEXT        NOT NULL,
    -- Counts transitions; exposed as the ETag. Saves compare and set on it.
    version         BIGINT      NOT NULL,
    creation_date   TIMESTAMPTZ NOT NULL,
    last_update     TIMESTAMPTZ NOT NULL,
    previous        JSONB,
    applied_version BIGINT      NOT NULL
);

CREATE INDEX board_composition_author ON board_composition (organization_id, author_id, creation_date DESC);
