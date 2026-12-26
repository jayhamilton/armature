-- Notification preferences (SPEC-INC-09, 09c): each person's channels in the order to try them, as a JSON list of
-- { channel, address, urgentOnly }. One row per person.

CREATE TABLE notification_preference (
    owner_id        TEXT  PRIMARY KEY,
    organization_id TEXT  NOT NULL,
    channels        JSONB NOT NULL
);
