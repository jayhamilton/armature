-- Boards, their rows, and their gadget instances (ADR-0003, INC-01b).
-- A board is one aggregate: it loads and saves as a unit, so rows and gadget instances have no
-- life of their own here and are replaced whenever their board is saved.

CREATE TABLE board (
    id            TEXT        PRIMARY KEY,
    -- Insertion order, so "oldest first" stays stable when two boards share a creation_date.
    seq           BIGINT      GENERATED ALWAYS AS IDENTITY UNIQUE,
    title         TEXT        NOT NULL,
    description   TEXT,
    icon          TEXT,
    content_width TEXT,
    state         TEXT        NOT NULL,
    -- Counts changes; exposed as the ETag. Saves compare and set on it.
    version       BIGINT      NOT NULL,
    creation_date TIMESTAMPTZ NOT NULL,
    last_update   TIMESTAMPTZ NOT NULL
);

CREATE TABLE board_row (
    board_id TEXT    NOT NULL REFERENCES board (id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    row_id   TEXT    NOT NULL,
    layout   TEXT    NOT NULL,
    PRIMARY KEY (board_id, position)
);

CREATE TABLE gadget_instance (
    board_id     TEXT    NOT NULL REFERENCES board (id) ON DELETE CASCADE,
    position     INTEGER NOT NULL,
    gadget_id    TEXT    NOT NULL UNIQUE,
    type         TEXT    NOT NULL,
    title        TEXT,
    row_id       TEXT    NOT NULL,
    column_index INTEGER NOT NULL,
    order_index  INTEGER NOT NULL,
    -- Property values vary by gadget type, so they are JSON rather than columns.
    properties   JSONB   NOT NULL DEFAULT '{}'::jsonb,
    PRIMARY KEY (board_id, position)
);

CREATE INDEX gadget_instance_type ON gadget_instance (type);
