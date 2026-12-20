-- Authorization (plan, "Authorization: roles and permissions, owned by Armature"; INC-01c2).
-- Permissions and roles are seeded here exactly as the Permission and Role enums define them;
-- RoleCatalogTest fails if the two drift apart.

CREATE TABLE permission (
    code TEXT PRIMARY KEY
);

INSERT INTO permission (code) VALUES
    ('board:read'), ('board:edit'), ('board:publish'), ('board:lock'), ('board:share'), ('board:archive'),
    ('agent:compose'), ('answer:pin'), ('capability:manage'), ('org:manage'), ('audit:read');

CREATE TABLE role (
    id         TEXT PRIMARY KEY,
    name       TEXT NOT NULL,
    scope_type TEXT NOT NULL CHECK (scope_type IN ('BOARD', 'ORGANIZATION', 'PLATFORM')),
    UNIQUE (id, scope_type)
);

INSERT INTO role (id, name, scope_type) VALUES
    ('board-viewer', 'Viewer', 'BOARD'),
    ('board-editor', 'Editor', 'BOARD'),
    ('board-owner', 'Owner', 'BOARD'),
    ('org-admin', 'Org Admin', 'ORGANIZATION'),
    ('support-agent', 'Support Agent', 'ORGANIZATION'),
    ('capability-admin', 'Capability Admin', 'PLATFORM'),
    ('platform-admin', 'Platform Admin', 'PLATFORM');

CREATE TABLE role_permission (
    role_id         TEXT NOT NULL REFERENCES role (id),
    permission_code TEXT NOT NULL REFERENCES permission (code),
    PRIMARY KEY (role_id, permission_code)
);

INSERT INTO role_permission (role_id, permission_code) VALUES
    ('board-viewer', 'board:read'),
    ('board-editor', 'board:read'), ('board-editor', 'board:edit'), ('board-editor', 'agent:compose'),
    ('board-editor', 'answer:pin'),
    ('board-owner', 'board:read'), ('board-owner', 'board:edit'), ('board-owner', 'board:publish'),
    ('board-owner', 'board:lock'), ('board-owner', 'board:share'), ('board-owner', 'board:archive'),
    ('board-owner', 'agent:compose'), ('board-owner', 'answer:pin'),
    ('org-admin', 'board:read'), ('org-admin', 'board:edit'), ('org-admin', 'board:publish'),
    ('org-admin', 'board:lock'), ('org-admin', 'board:share'), ('org-admin', 'board:archive'),
    ('org-admin', 'org:manage'), ('org-admin', 'audit:read'),
    ('support-agent', 'board:read'), ('support-agent', 'audit:read'),
    ('capability-admin', 'capability:manage');

-- Platform Admin holds every permission.
INSERT INTO role_permission (role_id, permission_code) SELECT 'platform-admin', code FROM permission;

-- A user holds a role at a scope: a board id, an organization id, or 'platform'. The foreign key on
-- (role_id, scope_type) refuses a role at a scope it does not belong to. Sharing a board (INC-01c3)
-- is a row here at BOARD scope.
CREATE TABLE role_assignment (
    user_id    TEXT NOT NULL REFERENCES user_account (id) ON DELETE CASCADE,
    role_id    TEXT NOT NULL,
    scope_type TEXT NOT NULL,
    scope_id   TEXT NOT NULL,
    PRIMARY KEY (user_id, role_id, scope_type, scope_id),
    FOREIGN KEY (role_id, scope_type) REFERENCES role (id, scope_type)
);

CREATE INDEX role_assignment_scope ON role_assignment (scope_type, scope_id);

-- Empty for now: later maps an external provider's roles or groups (for example Entra app roles)
-- to Armature roles, for the second ActorResolver adapter.
CREATE TABLE external_role_mapping (
    issuer         TEXT NOT NULL,
    external_value TEXT NOT NULL,
    role_id        TEXT NOT NULL REFERENCES role (id),
    PRIMARY KEY (issuer, external_value, role_id)
);
