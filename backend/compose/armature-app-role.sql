-- Runs once, when compose.yaml starts PostgreSQL on a new volume (SPEC-INC-10, 10b): the role the application should
-- connect as in production shape. Not a superuser, not the tables' owner, and without BYPASSRLS, so the row level
-- security policies apply to it. Flyway still migrates as the owner (armature). Development credentials only.
CREATE ROLE armature_app LOGIN PASSWORD 'armature_app' NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;
GRANT USAGE ON SCHEMA public TO armature_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE, TRUNCATE ON TABLES TO armature_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT USAGE, SELECT ON SEQUENCES TO armature_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT EXECUTE ON FUNCTIONS TO armature_app;
