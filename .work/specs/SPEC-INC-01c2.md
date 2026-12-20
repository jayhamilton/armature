# SPEC-INC-01c2: Board resources, part 3b (roles and `AccessPolicy`)

Status: **approved by the owner on 2026-12-20** with the five recommended decisions ("Build
INC-01c2"). Built on the same day; the amendments made during the build are listed at the end.
Branch for the build: `inc/01c2-roles-access-policy`, from `main` at `d77e313` (INC-01c merged,
PR #13).

This is part B of [SPEC-INC-01c](SPEC-INC-01c.md) (sections B1 to B5), brought up to date with what
part A actually built and with the [INC-01c report](../../docs/increments/INC-01c.md). Part B is
itself too big for one increment (see "Size" below), so this spec builds the first half, who may
do what, and leaves sharing to a short INC-01c3 (Decision 1).

## Goal

Decide what each caller may do, in one place. After this increment a person in an organization
sees only the boards they own or are entitled to by a role, a person who can read a board but not
change it is refused with a `403 not-permitted` problem, and the whole rule set is written down
in a generated permissions matrix that the build keeps honest.

## Vision outcome served

**No assumptions.** `AccessPolicy` is the single question every later increment asks: INC-02
shows or hides each HAL link with it, INC-03 and INC-07 filter an agent's tools with it. Building
it now, behind the API that already exists, means the links in INC-02 and the refusals here can
never disagree, because they ask the same code. It also keeps **Deliver anywhere** honest: a
board that follows you should not also follow everyone else in your organization.

## Demo at the end

Alice (Org Admin of Default) creates a board. Bob, a plain member of Default, lists boards and does
not see it, and its `href` answers `404`. Bob creates his own board; Alice sees and changes both.
Dave (Support Agent in Default, a new demo user) reads both boards, and his PATCH gets
`403 not-permitted` naming `board:edit`. Carol (Org Admin of Globex) still gets `404` for all of
them. `docs/security/permissions.md` shows every role, permission, and scope as a table. Every
step is in the `.http` walkthrough.

## Entry criteria (status)

- `inc/01c-identity` merged (done, PR #13, `d77e313`).
- CI green on GitHub for `main` (done: build, test, and diagrams on Linux and Windows all passed
  on `d77e313`).
- The 01c report's open items accepted as written (taken as accepted by merging PR #13).
- **Owner decisions needed:** the five at the end, above all Decision 1 (split again) and
  Decision 2 (where the Owner role comes from), which changes B1 of the approved spec.

## How part B is split (Decision 1)

| Inc | Scope | Demo |
| --- | --- | --- |
| **01c2** (this spec) | `permission`, `role`, `role_permission`, `role_assignment`, `external_role_mapping`; roles on `Actor`; `AccessPolicy` and method security on the board resources; `not-permitted` (also for CSRF refusals); authorization matrix test and `docs/security/permissions.md`; demo users get roles | Bob does not see Alice's board; Dave reads it and is refused a change; Carol still gets `404` |
| **01c3** (next, short spec) | Sharing: `/roleAssignment` (share, list, unshare), read only `/user` and `/role`; `BoardRemoved` removing a board's assignments; `sharing.http`; sequence *share a board* | Alice shares her board with Bob as a Viewer; Bob reads it, his PATCH gets `403`; unsharing hides it again |

01c3 keeps the suffix scheme so that 01d stays the local first UI every report points to. Until
01c3, the owner reference's `href` (`/user/{id}`) still answers `404`, as the 01c report says.

## Scope

### 1. Permissions and roles (PostgreSQL and in memory)

- One definition in the identity module, `RoleCatalog`: a `Permission` enum (the plan's eleven
  codes) and a `Role` enum, each role with its scope type and permissions:
  - Board scope: Viewer (`board:read`), Editor (Viewer plus `board:edit`, `agent:compose`,
    `answer:pin`), Owner (every `board:*`, plus `agent:compose`, `answer:pin`).
  - Organization scope: Org Admin (every `board:*` on every board in the organization, plus
    `org:manage`, `audit:read`), Support Agent (`board:read` on every board in the organization,
    plus `audit:read`).
  - Platform scope: Capability Admin (`capability:manage`), Platform Admin (every permission).
  - `agent:compose`, `answer:pin`, `board:publish`, `board:lock`, `board:archive`, and
    `board:share` are granted but nothing checks them yet (INC-02, INC-03, INC-05, 01c3).
- Flyway `V3__authorization.sql`: `permission`, `role` (with `scope_type`), `role_permission`,
  `role_assignment` (`user_id`, `role_id`, `scope_type`, `scope_id`, unique on all four), and
  `external_role_mapping` (created empty). The migration seeds permissions and roles;
  `RoleCatalogTest` reads them back on PostgreSQL and fails if they differ from `RoleCatalog`, so
  the two cannot drift.
- `RoleAssignmentStore` (secondary port, in `internal`): assignments for a user at organization
  and platform scope, assignments for a user on one board, save, remove. Two adapters, in memory
  (default profile) and `JdbcClient` on `postgres` (the style `JdbcIdentityStore` set), both
  passing `RoleAssignmentStoreContract` (spec decision 2 of 01c, carried forward). Board scope
  assignments are stored and tested now; 01c3 adds the API that writes them.

### 2. Roles on the `Actor` (Decision 4)

- `Actor` gains `roles`: its organization scope roles (for its own organization) and platform
  scope roles, as `Role` values. `LocalActorResolver` reads them from `RoleAssignmentStore` on
  every resolve, so a change of role is immediate, the same reason it reads the organization from
  the store and not the token. `ActorResolverContract` gains a case: roles come from the store.
- Board scope roles are not on the `Actor`; `AccessPolicy` looks them up for the board in question.

### 3. `AccessPolicy`

- Published API of the identity module:
  `boolean permits(Actor actor, Permission permission, ProtectedResource resource)`, where
  `ProtectedResource` is a small value the board module builds: type (`Board`), id, organization
  id, owner id, and lifecycle state (unused until INC-02, there so INC-02 adds rules without
  changing the signature).
- How it answers, in order:
  1. **Tenant rule:** another organization's resource is never permitted, whatever the roles,
     except for Platform Admin (as approved in B2 of SPEC-INC-01c; no demo user holds it).
  2. **Owner:** the board's owner holds the Owner role's permissions on it (Decision 2).
  3. **Board scope:** roles assigned to the actor on this board.
  4. **Organization scope**, then **platform scope**: roles on the `Actor`.
- Built from small rules (`TenantRule`, `OwnerRule`, `RoleAtScopeRule`) combined with `allOf` and
  `anyOf`. The identity module may not depend on `tmf`, and `tmf.Specification` evaluates JSON for
  filters, so these rules are their own small sealed `AccessRule` interface: the same
  Specification pattern a second time, tagged `@DesignPattern` with the usual Javadoc headings,
  and a short "second example" section on `docs/patterns/interpreter-specification.md`.
- It stays a single class, not a port (the plan: "Unchanged; it never sees where roles came
  from").

### 4. Enforcement on the board resources

- `@EnableMethodSecurity`, and `@PreAuthorize("hasPermission(#id, 'Board', 'board:edit')")` (and
  `board:read` for reads) on `BoardService`'s single board operations, as the plan says. A
  `PermissionEvaluator` in identity's `internal` resolves the `Actor` and asks `AccessPolicy`.
- To evaluate `hasPermission(#id, 'Board', ...)` identity needs the board's organization and
  owner. It asks through a small interface it owns, `ScopedResources` ("which resource is this id,
  and whose?"), which the board module implements for `Board` and `GadgetInstance` (a gadget
  instance answers as the board that holds it). The module dependency still points from board to
  identity: Dependency inversion, with a teaching note.
- Which permission each operation needs: reads `board:read`; changing details, rows, or gadget
  instances `board:edit`; deleting a board `board:archive` (the plan has no `board:delete`, and
  removing is the strongest change an Owner makes; INC-02's lifecycle can split archive from
  delete). Creating a board needs only membership of the organization, as today.
- Lists (`/board`, `/gadgetInstance`) are filtered to what the actor may read, in the service.
  Counts and paging work on the filtered list, so `X-Total-Count` never reveals hidden boards.
- An actor who may not read a board gets `404 resource-not-found`, exactly as for another
  organization's board; one who may read it but lacks the permission gets `403 not-permitted`
  (Decision 3). The evaluator checks `board:read` first and raises not found itself.

### 5. Problem type `not-permitted`

- Through `armature-add-problem-type`: `not-permitted` (403, `ARM-AUTH-403-NOT-PERMITTED`), help
  page, producing test. An `AccessDeniedHandler` writes it through `ProblemBuilder`. Its `detail`
  names the missing permission (for example `board:edit`), never the roles the actor lacks.
- A CSRF refusal becomes `not-permitted` too, with a `detail` saying the request needs the CSRF
  token, replacing Spring Security's plain `403` (the 01c report's open item).

### 6. Authorization matrix

- `AuthorizationMatrixTest`: table driven over every role, every permission, and every scope,
  against `AccessPolicy`, plus a cross tenant case for every role (only Platform Admin crosses)
  and the owner rule. Lifecycle states join the table in INC-02.
- It writes `docs/security/permissions.md` and fails when the committed file is stale, the same
  way `PatternCatalogTest` keeps the pattern catalog current.

### 7. Demo users get roles (Decision 5)

- Alice: Org Admin of Default (so she also reaches the ownerless boards from before identity, as
  decision 5 of 01c intended). Bob: no organization role. Carol: Org Admin of Globex. **New:**
  Dave (`dave@example.com`), Support Agent in Default, so the walkthrough can show a `403`.
- `DemoUsers` assigns these idempotently, as it creates the users now.

## Out of scope (and where it goes)

- Sharing, `/roleAssignment`, `/user`, `/role`, the `BoardRemoved` clean up, `sharing.http`, and
  the *share a board* sequence: INC-01c3.
- HAL links gated by `AccessPolicy`, the root resource's global affordances, and lifecycle rules
  in the policy: INC-02.
- Agents acting as the user and tool lists filtered by the policy: INC-03, INC-07, INC-08.
- Editing which permissions a role grants (the plan says "editable by admins"), custom roles, and
  role administration screens: later, with administration in INC-10 or after.
- The hosts signing in: INC-01d, unchanged.
- Entra and the `external_role_mapping` adapter: unchanged, later.

## Files and modules touched

| Area | Files |
| --- | --- |
| Backend, identity | `Actor` (roles), `Role`, `Permission`, `RoleCatalog`, `AccessPolicy`, `ProtectedResource`, `ScopedResources`, `AccessRule` and its three rules; `internal/RoleAssignmentStore` with `InMemoryRoleAssignmentStore` and `JdbcRoleAssignmentStore`, `LocalActorResolver`, `AccessPolicyPermissionEvaluator`, `ProblemAccessDeniedHandler`, `IdentitySecurityConfiguration` (method security, access denied and CSRF handling), `DemoUsers`; `package-info` |
| Backend, board | `BoardService` (`@PreAuthorize`, filtered lists), `BoardScopedResources` (implements `ScopedResources`), the board's `ProtectedResource` view |
| Backend, problem | `ProblemType` (one entry), `NotPermittedException` |
| Backend, build | `db/migration/V3__authorization.sql`; no new dependency (method security is in Spring Security, already on the classpath) |
| Backend, tests | `RoleAssignmentStoreContract` and both adapter tests, `RoleCatalogTest`, `AccessPolicyTest`, `AuthorizationMatrixTest`, `BoardAuthorizationApiTest` (the demo, through the API), `ActorResolverContract` (roles), `TenantIsolationApiTest` (Bob no longer reads Alice's board), `ProblemCatalogTest` coverage |
| HTTP | `backend/http/board-resources.http` (Bob, Dave, and the `403`) |
| Docs | `docs/help/problems/not-permitted.md`; `docs/security/README.md` and generated `permissions.md`; ADR-0024 (an unreadable board is not found, and owners hold the Owner role by ownership); `docs/patterns/interpreter-specification.md` (second example); armature-ms component view (`AccessPolicy`); module diagrams regenerated; `backend/README.md` (Dave and roles) |
| Report | `docs/increments/INC-01c2.md` |

## Tests and checks that gate completion

- `cd backend && ./mvnw -q test` passes, including `ModularityTest` (board reaches only identity's
  published API), `PatternCatalogTest`, `ProblemCatalogTest`, `ApiPathTest`, `HttpFileTest`, and the
  ArchUnit rules.
- Both `RoleAssignmentStore` adapters pass their contract, and `RoleCatalogTest` passes on
  PostgreSQL (Linux with Docker); the report says which platform ran them.
- Every row of the matrix has a test, and `permissions.md` is current.
- Through the API: a member without a role neither lists nor finds another member's board; a
  Support Agent reads and gets `403 not-permitted` on PATCH, DELETE, and on a gadget instance; an
  Org Admin reads and changes any board in the organization; every role still gets `404` across
  organizations.
- A CSRF refusal is a `not-permitted` problem.
- Both hosts still build and pass their conformance suites (they do not call board resources).
- Docs workflow: diagrams up to date, `check-svg.sh` passes.

## Size

Part A was estimated at 1,750 changed lines and came to about 2,500, much of the difference being
teaching Javadoc. Measured against that, all of part B in one increment would be about 2,400.

| | Production | Tests | Docs and walkthrough | Total |
| --- | --- | --- | --- | --- |
| 01c2 (this spec) | about 700 | about 550 | about 250 | about 1,500 |
| 01c3 (sharing) | about 450 | about 400 | about 200 | about 1,050 |

These exclude generated SVG, the spec, and the report. If 01c2 runs clearly past 2,000, I stop and
propose moving the matrix generator, or the CSRF problem, into 01c3.

## Decisions for the owner

1. **Split part B again.** Build it as **01c2 (roles and `AccessPolicy`)** and **01c3
   (sharing)**, each with its own pull request and report, or as one increment of about 2,400
   lines. **Recommended: split**, because part A showed my estimates run about 40 percent low,
   and each half is demoable on its own.
2. **Where a board's Owner role comes from.** The board's own `owner` (set once at creation) gives
   its owner the Owner permissions; or, as B1 of SPEC-INC-01c said, creating a board also writes an
   Owner assignment into `role_assignment`. **Recommended: from the board's owner.** It keeps one
   source of truth, avoids a write that spans two modules on every create, and needs no clean up
   for owner rows. Sharing in 01c3 can still grant a second Owner by assignment. This changes an
   approved line, so it needs your yes.
3. **A board in your own organization that you may not read.** Answer `404 resource-not-found`,
   the same as another organization's board, and keep `403 not-permitted` for a board you can read
   but may not change; or answer `403` for any board in your organization. **Recommended: 404**,
   because a board that has not been shared with you should not reveal that it exists. This
   follows decision 6 of 01c ("`403` stays for where the person knows the board exists").
4. **Which roles travel on the `Actor`.** Organization and platform roles on the `Actor`, with
   board roles looked up for the board being checked; or every assignment on the `Actor`.
   **Recommended: organization and platform only**, because one person can be shared thousands of
   boards, and a check only ever needs the roles for one board.
5. **Demo roles.** Alice Org Admin of Default, Bob no role, Carol Org Admin of Globex, and a new
   demo user Dave as Support Agent in Default; or give Bob the Support Agent role and add no one.
   **Recommended: add Dave**, because a Support Agent reads every board in the organization, which
   would spoil 01c3's demo of Bob seeing a board only after it is shared.

Carried forward unchanged from the approved SPEC-INC-01c: both profiles get an in memory adapter
(decision 2), another organization's board is `404` (decision 6), a board is seen only by its
owner, the people it is shared with, Org Admins, and Support Agents, with sharing inside one
organization (decision 7), only board resources need sign in until 01d (decision 4), and the
Platform Admin exception to the tenant rule (B2).

## Amendments made during the build (2026-12-20, for review)

Recorded here so the spec matches what was built; each is in the INC-01c2 report.

1. **No `RoleCatalog` class.** The `Role` and `Permission` enums are the one definition, with a
   small public `Scope` enum beside them. The check that migration V3 seeds the same rows is
   `JdbcRoleAssignmentStoreTest.Catalog`, because it needs the PostgreSQL context that test
   already starts.
2. **Two `ScopedResources`,** one for `Board` and one for `GadgetInstance` (which answers as its
   board), found by `@type` in a registry inside the evaluator, so a new protected type is a new
   class and no `switch`.
3. **The evaluator never answers `false`.** It raises `resource-not-found` or `not-permitted`
   itself, so the refusal can name the permission. `ProblemAccessDeniedHandler` turns Spring
   Security's own filter refusals (in practice CSRF) into `not-permitted`.
4. **`BoardService` no longer filters by organization itself;** the tenant rule in `AccessPolicy`
   does, so the Platform Admin exception means the same everywhere. Lists still start from the
   actor's own organization.
5. **`Principals`,** a small helper shared by the argument resolver and the evaluator, turns Spring
   Security's authentication into an `Actor`.
6. **Capability Admin keeps `capability:manage` in every organization,** because it is a platform
   role; it holds no board permission, so the tenant rule for boards is unchanged. The matrix shows it.
7. **`role_assignment`** has a foreign key on `(role_id, scope_type)`, so the database refuses a
   role at the wrong scope, and its rows go when the user does.
8. **`SignedInClients.approveDevice`** now copes with a person who confirmed the CLI client
   earlier in the same test context (Bob signs in twice across tests).
