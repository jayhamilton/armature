-- Subscribing at /hub sends an organization's events to another system, so it needs a permission of its own
-- (SPEC-INC-10, 10c): Org Admin holds it, and Platform Admin, who holds every permission.
INSERT INTO permission (code) VALUES ('hub:subscribe');
INSERT INTO role_permission (role_id, permission_code) VALUES
    ('org-admin', 'hub:subscribe'),
    ('platform-admin', 'hub:subscribe');
