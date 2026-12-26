-- Row level security (SPEC-INC-10, 10b): one tenant's rows cannot reach another, even when a query forgets to ask.
--
-- Armature sets armature.organization on every connection it takes from the pool (TenantDataSource): the caller's
-- organization in a request by a person, '*' for a Platform Admin and for work outside any request (scheduled jobs,
-- listeners after commit, startup), and '' for a request with nobody signed in. A row is visible, and may be written,
-- only when its organization is the one set, or the setting is '*'. An unset or empty setting sees nothing.
--
-- FORCE applies the policies to the tables' owner too. A superuser, or a role with BYPASSRLS, still bypasses them, so
-- the application must connect as a role that is neither (armature_app in the tests and in compose.yaml).

CREATE FUNCTION armature_tenant_allows(row_organization TEXT) RETURNS BOOLEAN
    LANGUAGE sql STABLE
AS $$
    SELECT coalesce(current_setting('armature.organization', true), '') = '*'
        OR (row_organization IS NOT NULL
            AND row_organization = nullif(current_setting('armature.organization', true), ''))
$$;

ALTER TABLE board ENABLE ROW LEVEL SECURITY;
ALTER TABLE board FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON board USING (armature_tenant_allows(organization_id));

-- A board's rows and gadget instances belong to its organization.
ALTER TABLE board_row ENABLE ROW LEVEL SECURITY;
ALTER TABLE board_row FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON board_row USING (EXISTS (SELECT 1 FROM board WHERE board.id = board_row.board_id));

ALTER TABLE gadget_instance ENABLE ROW LEVEL SECURITY;
ALTER TABLE gadget_instance FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON gadget_instance USING (EXISTS (SELECT 1 FROM board WHERE board.id = gadget_instance.board_id));

ALTER TABLE board_composition ENABLE ROW LEVEL SECURITY;
ALTER TABLE board_composition FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON board_composition USING (armature_tenant_allows(organization_id));

ALTER TABLE answer ENABLE ROW LEVEL SECURITY;
ALTER TABLE answer FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON answer USING (armature_tenant_allows(organization_id));

ALTER TABLE pinned_answer ENABLE ROW LEVEL SECURITY;
ALTER TABLE pinned_answer FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON pinned_answer USING (armature_tenant_allows(organization_id));

ALTER TABLE hub_subscription ENABLE ROW LEVEL SECURITY;
ALTER TABLE hub_subscription FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON hub_subscription USING (armature_tenant_allows(organization_id));

ALTER TABLE notification_preference ENABLE ROW LEVEL SECURITY;
ALTER TABLE notification_preference FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON notification_preference USING (armature_tenant_allows(organization_id));

ALTER TABLE digest ENABLE ROW LEVEL SECURITY;
ALTER TABLE digest FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant ON digest USING (armature_tenant_allows(organization_id));

ALTER TABLE audit_event ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_event FORCE ROW LEVEL SECURITY;
-- The trail is read per organization, but anyone may add to it: a failed sign in, or a request with nobody signed in,
-- is recorded from a connection that sees no organization (and belongs to one, or to none). There is no UPDATE or
-- DELETE policy, so the application's role can change or remove no entry at all.
CREATE POLICY tenant ON audit_event FOR SELECT USING (armature_tenant_allows(organization_id));
CREATE POLICY append ON audit_event FOR INSERT WITH CHECK (true);
