-- Pinned answers (SPEC-INC-05, 05b): an answer put on a board as a gadget, and kept current. One per
-- answer. The answer, board, and gadget are not foreign keys: a pinned answer is checked against them when
-- it is refreshed, and one whose gadget is gone is deleted then.

CREATE TABLE pinned_answer (
    id              TEXT        PRIMARY KEY,
    organization_id TEXT        NOT NULL,
    owner_id        TEXT        NOT NULL,
    answer_id       TEXT        NOT NULL UNIQUE,
    question        TEXT        NOT NULL,
    board_id        TEXT        NOT NULL,
    gadget_id       TEXT        NOT NULL,
    state           TEXT        NOT NULL,
    value           JSONB       NOT NULL,
    refreshed_at    TIMESTAMPTZ NOT NULL,
    -- The problem of the last failed refresh (type, title, detail), while FAILED.
    failure         JSONB,
    -- Counts changes; saves compare and set on it.
    version         BIGINT      NOT NULL,
    creation_date   TIMESTAMPTZ NOT NULL,
    last_update     TIMESTAMPTZ NOT NULL
);

CREATE INDEX pinned_answer_owner ON pinned_answer (organization_id, owner_id, creation_date DESC);
