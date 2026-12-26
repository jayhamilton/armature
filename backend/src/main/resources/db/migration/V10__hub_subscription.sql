-- Hub subscriptions (SPEC-INC-09, 09b): someone outside Armature asked to be told of Armature's events by webhook.
-- event_types is the types asked for, comma separated, or empty for every type. The secret signs deliveries
-- (Standard Webhooks); it is needed in clear to sign, as an endpoint's credential is.

CREATE TABLE hub_subscription (
    id              TEXT        PRIMARY KEY,
    organization_id TEXT        NOT NULL,
    owner_id        TEXT        NOT NULL,
    callback        TEXT        NOT NULL,
    event_types     TEXT        NOT NULL,
    secret          TEXT        NOT NULL,
    creation_date   TIMESTAMPTZ NOT NULL,
    -- How the last delivery went: event, type, at, status, attempts.
    last_delivery   JSONB
);

CREATE INDEX hub_subscription_owner ON hub_subscription (organization_id, owner_id, creation_date);
