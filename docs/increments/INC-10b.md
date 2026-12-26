# INC-10b: Row level security

Spec: [`.work/specs/SPEC-INC-10.md`](../../.work/specs/SPEC-INC-10.md), the INC-10b section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/10b-row-level-security`, from 10a (PR #62).

## 1. Goal and vision link

The second part of production shape: one tenant's rows cannot reach another even when a query forgets to filter.
`AccessPolicy` has kept tenants apart in the application since INC-01c; now PostgreSQL does too, where the rows are.
Serves **the argument**: a consolidated platform holds every customer's data in one place, so the tenant rule needs a
second lock.

## 2. What was built

| Piece | What it does |
| --- | --- |
| `V14__row_level_security.sql` | `ENABLE` and `FORCE ROW LEVEL SECURITY` with one policy on each of the ten tables that belong to an organization; rows and gadget instances follow their board; the audit trail may be added to by anyone, read per organization, and neither changed nor removed |
| `TenantDataSource` (identity) | A Decorator over the `DataSource` on the `postgres` profile: each connection gets `armature.organization` set before use |
| `TenantOfThisThread` (identity) | Decides the setting: the signed in person's organization, `*` for a Platform Admin or for work outside any request, nothing for a request with nobody signed in; a filter in Armature's security chain marks requests |
| `PostgresTest` | The application connects as `armature_app` (not a superuser, not the owner, no `BYPASSRLS`); Flyway migrates as the owner. Every PostgreSQL test now runs under the policies |
| `compose.yaml` | A new volume also gets `armature_app`; the properties file shows how to run as it |
| Docs | [`docs/security/row-level-security.md`](../security/row-level-security.md), the security README, and a new pattern page, [Decorator](../patterns/decorator.md) |

One configuration change was needed on the way: Spring Modulith tried to create its event table at startup even
though Flyway owns it (V5), which a role that cannot create tables refuses; `application-postgres.properties` now turns
that off.

## 3. Diagrams changed

None: the decorator lives inside the identity module, and no module dependency changed.

## 4. Decisions

- **A person on the thread decides first** (amends the spec's item 2): jobs that act as a person (`ActingAs`, as the
  refresher and digests do) are held to that person's organization, not given every tenant.
- **Requests are marked by a filter in Armature's security chain,** not by Spring's request holder, which tests bind to
  every thread.
- **The local default stays the owner** (spec decision 5), so Steve's existing volume keeps working; tests and the
  production notes use `armature_app`.

## 5. Evidence

`RowLevelSecurityTest`, as `armature_app`: the role is neither a superuser nor `BYPASSRLS`; set for Globex, a
connection counts no Default boards or gadget instances, cannot insert a Default board ("violates row-level security"),
and updates and deletes none; set for Default it sees them; set to nothing it sees no board at all; an audit entry can
be inserted with no organization set but not updated or deleted, even with `*`. `TenantDataSource` gives `*` outside a
request, `globex` while acting as Carol, nothing in a marked request with nobody signed in, and `*` for a Platform
Admin. Every other PostgreSQL test (boards over the API, compositions, answers, pinned answers, hub subscriptions,
preferences, digests, the audit trail, events) passes as `armature_app`.

## 6. Not done and why

- **Locally the policies are not enforced by default,** since compose's default user is a superuser; switching is four
  environment variables, documented.
- **Migrations after V14 that touch tenant rows** must set `*` first; written in the migration and the docs.
- **The in memory adapters** rely on `AccessPolicy` alone, as before.

## 7. Next part's entry criteria

10b merged on green checks. 10c attacks REST, MCP, and A2A on purpose, with both locks in place.
