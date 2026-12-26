-- The role the application connects as in the PostgreSQL tests (SPEC-INC-10, 10b): not a superuser, not the tables'
-- owner, and without BYPASSRLS, so the row level security policies apply to every query it makes. Flyway runs as the
-- container's owner role; the default privileges below give this role what it needs on what Flyway creates.
CREATE ROLE armature_app LOGIN PASSWORD 'armature_app' NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;
GRANT USAGE ON SCHEMA public TO armature_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE, TRUNCATE ON TABLES TO armature_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT USAGE, SELECT ON SEQUENCES TO armature_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT EXECUTE ON FUNCTIONS TO armature_app;
