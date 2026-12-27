# Row level security

One organization's rows cannot reach another, even if a query forgets to ask (SPEC-INC-10, 10b). `AccessPolicy`
already applies the tenant rule in the application; PostgreSQL applies it again where the rows are.

## How it works

1. **Every tenant table has a policy** (migration `V14__row_level_security.sql`): `board`, `board_row` and
   `gadget_instance` (through their board), `board_composition`, `answer`, `pinned_answer`, `hub_subscription`,
   `notification_preference`, `digest`, and `audit_event`; and, since V18, `endpoint`, `dataset`, and `approved_host`. A row is visible, and may be written, only when its
   `organization_id` equals the connection's `armature.organization` setting, or that setting is `*`. An unset or
   empty setting sees nothing. `FORCE ROW LEVEL SECURITY` holds the tables' owner to the policies too.
2. **Every connection carries the setting.** On the `postgres` profile the application's `DataSource` is wrapped in
   `TenantDataSource` (a Decorator), which sets `armature.organization` on each connection it hands out, from whoever
   the work on that thread is for (`TenantOfThisThread`):

   | The work on the thread | Setting | Why |
   | --- | --- | --- |
   | A person signed in (a request, or work done `ActingAs` them) | Their organization | The tenant rule |
   | A Platform Admin | `*` | The plan's one exception to the tenant rule |
   | A request with nobody known signed in | empty: no rows | Fails closed |
   | Anything else: scheduled jobs, listeners after commit, startup | `*` | The system crosses tenants legitimately (digests, refreshes, hub deliveries), and each of those acts as a person where it reads for one |

3. **The audit trail is append only for the application too:** anyone may insert an entry, reading is per
   organization, and there is no update or delete policy, so the application's role cannot change or remove an entry.

The identity tables (`organization`, `user_account`, `role_assignment`) and the platform's tables (`capability`, the
event publication registry) have no policy: finding who is signed in must work before their organization is known,
and capabilities belong to the platform.

## The role the application connects as

PostgreSQL does not apply row level security to a superuser or a role with `BYPASSRLS`. So the application must
connect as a role that is neither; Flyway migrates as the owner.

- **Tests:** `PostgresTest` starts its container with `armature_app` (not a superuser, not the owner, no
  `BYPASSRLS`) and runs the whole application as it, so every PostgreSQL test runs under the policies.
  `RowLevelSecurityTest` checks the policies with plain SQL as that role.
- **Local (`compose.yaml`):** a new volume gets `armature_app` too, but the default connection is still the owner
  `armature`, a superuser, so existing volumes keep working. `application-postgres.properties` shows the four
  variables that run in production shape.
- **Production:** create a login role like `armature_app` (`backend/compose/armature-app-role.sql`), grant it the
  table privileges, connect the application as it, and give Flyway the owner's credentials (`SPRING_FLYWAY_USER`).

## What it does not cover

- **A superuser or the owner connecting directly** bypasses nothing they could not already change; the policies bind
  the application.
- **A later migration** that reads or changes tenant rows must set `armature.organization` to `*` first, or it sees
  none (Flyway's own connection carries no setting when it runs as a separate user).
- **The in memory adapters** (no database) rely on `AccessPolicy` alone, as before.
