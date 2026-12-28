-- Each person's appearance (SPEC-INC-17): the theme they chose, by its id in contracts/themes/themes.json. One row per
-- person; no row until they choose.

CREATE TABLE appearance (
    owner_id        TEXT PRIMARY KEY,
    organization_id TEXT NOT NULL,
    theme           TEXT NOT NULL
);

-- The tenant rule, as V14 gives it to notification preferences.
ALTER TABLE appearance ENABLE ROW LEVEL SECURITY;
ALTER TABLE appearance FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON appearance USING (armature_tenant_allows(organization_id));
