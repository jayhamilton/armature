-- Digests (SPEC-INC-09, 09d): a board sent to its owner on a schedule. schedule is { every, day, time, zone };
-- channels a JSON list of channel ids; last_run { at, outcome, notification }.

CREATE TABLE digest (
    id              TEXT        PRIMARY KEY,
    organization_id TEXT        NOT NULL,
    owner_id        TEXT        NOT NULL,
    board_id        TEXT        NOT NULL,
    schedule        JSONB       NOT NULL,
    channels        JSONB       NOT NULL,
    creation_date   TIMESTAMPTZ NOT NULL,
    next_run        TIMESTAMPTZ NOT NULL,
    last_run        JSONB
);

CREATE INDEX digest_owner ON digest (organization_id, owner_id, creation_date);
CREATE INDEX digest_next_run ON digest (next_run);
