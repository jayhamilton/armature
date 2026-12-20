# SPEC-INC-01c3: Board resources, part 3c (sharing)

Status: **decided and built on 2026-12-20.** The owner first asked for this spec for approval, then
the same evening decided that increments go ahead without waiting for approval
([ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md)). The six decisions at the
end were taken as recommended; the amendments made during the build are listed after them.
Branch: `inc/01c3-board-sharing`, from `main` at `b6cf755` (INC-01c2 merged as PR #14, then the
process change as PR #15).

This is the second half of part B of [SPEC-INC-01c](SPEC-INC-01c.md) (section B4), split out by
decision 1 of [SPEC-INC-01c2](SPEC-INC-01c2.md) and brought up to date with what INC-01c2 actually
built ([INC-01c2 report](../../docs/increments/INC-01c2.md), section 7, lists the scope).

## Goal

Let a board's owner share it with someone in the same organization, and take it back. After this
increment a person sees another member's board only once it has been shared with them, at the role
it was shared with, and finds whom to share with through a read only `/user` resource. Sharing is
simply a role assignment at board scope, as the plan says, so `AccessPolicy` does not change: its
board scope rule, built in INC-01c2, has been waiting for assignments to read.

## Vision outcome served

**Deliver anywhere.** A board that follows its owner to any client can now follow the people it is
shared with, and no one else. **No assumptions:** whether someone may share, read, or change is
still answered by the one `AccessPolicy`, so INC-02's `share` link and this increment's refusals
cannot disagree.

## Demo at the end

Alice (Org Admin of Default) creates a board; Bob (no role) gets `404` for it. Alice finds Bob with
`GET /user?email=bob@example.com` and shares the board with him as a Viewer. Bob now lists and
reads it, his PATCH gets `403 not-permitted` naming `board:edit`, and his attempt to share it with
Dave gets `403` naming `board:share`. Alice lists who the board is shared with
(`GET /roleAssignment?scope.id=...`). Sharing it with Carol (Globex) is refused, and so is sharing
it with Bob a second time. Alice unshares it, and Bob gets `404` again. A board that is deleted
takes its shares with it. Bob's board shows Alice's owner reference, and its `href` (`/user/{id}`)
now answers `200`. Every step is in a new `backend/http/sharing.http`.

## Entry criteria (status)

- `inc/01c2-roles-access-policy` merged (done, PR #14, `e8ba321`).
- CI green on GitHub for `main` (done: build, test, and diagrams on Linux and Windows all passed
  on `e8ba321`).
- The INC-01c2 report's open items accepted as written (taken as accepted by merging PR #14).
- Decisions: the six at the end, taken as recommended under ADR-0025. Decisions 2 and 5 change
  lines of B4 in the approved SPEC-INC-01c; the report says so.

## Scope

### 1. Assignments get an id (Decision 3)

- Flyway `V4__role_assignment_id.sql`: adds `id TEXT` to `role_assignment`, fills it for the rows
  that exist (the demo users' organization roles) with `gen_random_uuid()`, then makes it the
  primary key. The old primary key on the four columns stays as a unique constraint, so the store
  stays idempotent. Also adds `created TIMESTAMPTZ NOT NULL DEFAULT now()`, so a list can show when
  a board was shared.
- `RoleAssignment` gains `id` and `created`. `RoleAssignmentStore` gains four methods, all covered
  by `RoleAssignmentStoreContract` on both adapters:
  - `byId(id)`;
  - `onScope(scope, scopeId)`: everyone with a role on one board;
  - `onBoardsInOrganization(organizationId)`: board scope assignments held by the organization's
    members, for the unfiltered list;
  - `revokeAllOn(scope, scopeId)`: for a removed board.

### 2. `/roleAssignment`: share, list, read, unshare

Through `armature-add-rest-resource`, in the identity module (Decision 1). TMF 630 shaped, like
`/board`: `fields`, filters, `sort`, `offset` and `limit`, count headers, `201` with `Location`,
`204` on delete. No PATCH (Decision 4).

Representation:

```json
{
  "id": "…", "href": "/roleAssignment/…", "@type": "RoleAssignment",
  "user":  { "id": "…", "href": "/user/…", "@type": "User", "name": "Bob" },
  "role":  { "id": "board-viewer", "href": "/role/board-viewer", "@type": "Role", "name": "Viewer" },
  "scope": { "id": "…", "href": "/board/…", "@referredType": "Board" },
  "created": "2026-12-20T…Z"
}
```

| Request | Needs | Answers |
| --- | --- | --- |
| `POST /roleAssignment` with `user.id`, `role.id`, `scope` (`@referredType: Board`, `id`) | `board:share` on that board | `201`. Board you cannot read: `404`. Board you can read but may not share: `403 not-permitted` naming `board:share` |
| `GET /roleAssignment` (filters such as `scope.id=`, `user.id=`, `role.id=`) | Signed in | Board scope assignments on boards you may read (Decision 6); counts and paging on that filtered list |
| `GET /roleAssignment/{id}` | `board:read` on its board | `200`, else `404` |
| `DELETE /roleAssignment/{id}` | `board:share` on its board, or being the person it names (Decision 6) | `204`. One you cannot see: `404`. One you can see but may not remove: `403` |

Rules the service checks, each with its own test:

- `scope.@referredType` must be `Board`; anything else is `400 invalid-request` (Decision 5).
- `role.id` must be a board role (Viewer, Editor, Owner); an organization or platform role is
  `400 invalid-request`. Granting Owner is allowed, as decision 2 of SPEC-INC-01c2 foresaw.
- `user.id` must be an enabled member of the board's organization. Anyone else, whether they exist
  in another organization or not at all, is the same `400 invalid-request` ("no such member of your
  organization"), so the answer never reveals other organizations' users (sharing stays inside one
  organization, decision 7 of SPEC-INC-01c).
- The board's owner cannot be given a role on their own board (`400 invalid-request`): they hold
  Owner already, by ownership.
- A person holds at most one role on a board. A second share for the same person and board, at any
  role, is `409 already-shared` (a new problem type), whose detail and `_links.current` point at
  the existing assignment (Decision 4).
- Method security as in INC-01c2: `@PreAuthorize("hasPermission(#boardId, 'Board', 'board:share')")`
  on the service, so the refusal comes from the same evaluator and names the permission.

### 3. `/user` and `/role`, read only

- `/user` and `/user/{id}`: members of the caller's own organization only; another organization's
  user is `404`. Representation: `id`, `href`, `@type: User`, `name`, `email`, `organization`
  reference. Never the password hash or the enabled flag. Filterable by `email` (so a sharer can
  find whom to share with) and `name`. This completes the owner reference's `href` that boards
  have carried since INC-01c.
- `/role` and `/role/{id}`: every role with its `name`, `scope` (`board`, `organization`,
  `platform`), and `permissions`, straight from the `Role` enum. Any signed in caller may read
  them, because a sharer must be able to pick one. Changing roles stays out of scope (the plan puts
  role management behind `org:manage` and `capability:manage`, later).
- `IdentityStore` gains `usersInOrganization(organizationId)` on both adapters, with a
  contract case.

### 4. A removed board takes its shares with it (Decision 2)

- The identity module owns a small published event, `ProtectedResourceRemoved(type, id)`. The board
  module publishes it from `BoardService.delete` after the board is gone, and identity listens
  (`@EventListener`) and calls `revokeAllOn(BOARD, id)`.
- A plain, synchronous Spring application event, as B4 said. INC-02 moves it into the JDBC event
  publication registry with the other domain events. Until then, if the clean up failed after the
  board was deleted, the rows left behind point at a board that no longer exists, which grants
  nothing; the report says so.

### 5. Problem type `already-shared`

- Through `armature-add-problem-type`: `already-shared` (409, `ARM-SHARE-409-ALREADY-SHARED`),
  help page, producing test, `_links.current` to the existing assignment.

### 6. Sign in and modules

- `/roleAssignment/**`, `/user/**`, and `/role/**` join the paths that need sign in.
- The identity module adds `tmf` to its `allowedDependencies` (step 7 of
  `armature-add-rest-resource`). `tmf` depends only on `patterns` and `problem`, so this makes no
  cycle; `ModularityTest` checks it.

## Out of scope (and where it goes)

- Organization and platform scope assignments through the API (B4 offered organization scope with
  `org:manage`): with administration, INC-10 or after (Decision 5).
- Changing someone's role in place (PATCH on an assignment): later, if the UI needs it; until then
  unshare and share again (Decision 4).
- Lifecycle rules for sharing. The plan has a `PUBLISHED` board offer `share` and a `DRAFT` board
  not; in this increment a board can be shared in any state, as there is no lifecycle link yet.
  INC-02 adds the rule to `AccessPolicy` and hides the link; shares made before stay.
- The `share` HAL link itself and a "shared with" view: INC-02 and INC-01d.
- Sharing across organizations and guest accounts: not scheduled (decision 7 of SPEC-INC-01c).
- Recording who shared a board with whom in an audit trail: with `audit:read`, later.

## Files and modules touched

| Area | Files |
| --- | --- |
| Backend, identity | `ProtectedResourceRemoved` (published event); `package-info` (`tmf` allowed); `internal/RoleAssignment` (id, created), `RoleAssignmentStore` and both adapters (four methods), `IdentityStore` and both adapters (`usersInOrganization`), `SharingService`, `RemovedResourceListener`, `IdentitySecurityConfiguration` (paths); new `internal/web/` with `RoleAssignmentController`, `UserController`, `RoleController`, `IdentityRepresentations` |
| Backend, board | `BoardService.delete` publishes `ProtectedResourceRemoved` |
| Backend, problem | `ProblemType` (one entry), `AlreadySharedException` |
| Backend, build | `db/migration/V4__role_assignment_id.sql`; no new dependency |
| Backend, tests | `RoleAssignmentStoreContract` and `IdentityStoreContract` (new cases, both adapters); `SharingApiTest` (the demo and every rule in section 2); `UserAndRoleApiTest` (both resources, the conformance rows, other organizations' users are `404`); `BoardRemovalRevokesSharesTest`; `ProblemCatalogTest` coverage; `HttpFileTest` (new file) |
| HTTP | new `backend/http/sharing.http` |
| Docs | `docs/help/problems/already-shared.md`; `docs/api/tmf630-conformance.md` (three resources, references); `docs/security/README.md` (sharing, what needs sign in); ADR-0025 (sharing is a board scope assignment, one role per person per board, identity owns the removal event); sequence `share-a-board.puml`; C4 container and module diagrams regenerated; `backend/README.md` (sharing walkthrough) |
| Report | `docs/increments/INC-01c3.md` |

## Tests and checks that gate completion

- `cd backend && ./mvnw -q test` passes, including `ModularityTest`, `PatternCatalogTest`,
  `ProblemCatalogTest`, `ApiPathTest`, `HttpFileTest`, `AuthorizationMatrixTest`, and the ArchUnit
  rules.
- Both `RoleAssignmentStore` and both `IdentityStore` adapters pass their contracts, PostgreSQL
  included (Linux with Docker); the report says which platform ran them. Migration V4 is tested on a
  database that already holds V3's rows.
- Through the API: a Viewer reads and cannot change or share; an Editor changes and cannot share
  or delete; a person shared as Owner can share onward and delete; unsharing hides the board again;
  a person can remove their own share; a Support Agent sees the shares but cannot remove them; every
  role still gets `404` across organizations, for boards, users, and assignments.
- Deleting a board removes its assignments, on both profiles.
- Both hosts still build (no file under `web/` changes).
- Docs workflow: diagrams up to date, `check-svg.sh` passes.

## Size

INC-01c2 estimated 1,500 and came to about 2,100, much of the difference being teaching Javadoc.
SPEC-INC-01c2 estimated this half at 1,050; with what is now known (ids on assignments, the
removal event, a new problem type) it is larger:

| Production | Tests | Docs and walkthrough | Total |
| --- | --- | --- | --- |
| about 650 | about 500 | about 300 | about 1,450 |

These exclude generated SVG, the spec, and the report. If the build runs clearly past 2,000, I stop
and propose moving `/role` and the `already-shared` problem (a second share would then be refused
with `400 invalid-request`) into a follow up.

## Decisions taken

1. **Where the sharing resources live.** In the identity module, which already owns roles and
   assignments (B4 put them in `internal/web`), adding `tmf` to its allowed dependencies; or in a
   new `sharing` module that depends on identity, board, and tmf. **Recommended: identity.** The
   resources only read and write identity's own data, the module rule needs one word, and a module
   that owns no data of its own would be a layer, not a module.
2. **How identity hears that a board was removed.** B4 named the event `BoardRemoved`, published by
   the board module. Identity listening for a board type would make identity depend on board, and
   board already depends on identity, a cycle `ModularityTest` refuses. **Recommended: identity
   owns a `ProtectedResourceRemoved(type, id)` event and board publishes it**, the same dependency
   inversion as `ScopedResources`. The other way is board calling an identity method directly,
   which works but hides the reaction inside the board's delete. This renames an approved line.
3. **How an assignment is identified.** Migration V4 adds an `id` (UUID) and a `created` time,
   keeping the four columns unique; or the id is derived from the four columns (for example
   `bob:board-viewer:<board id>` encoded). **Recommended: a stored id.** Every other resource has
   one, a derived id would put user ids in every URL, and `created` gives the "shared on" date the
   UI will want.
4. **A second share for the same person and board.** Refuse it with a new `409 already-shared`
   pointing at the existing assignment (to change a role, unshare and share again); or let the
   new share replace the old one; or let a person hold several roles on one board, as the table
   allows. **Recommended: refuse with 409.** One role per person per board is what a person expects
   to see in a "shared with" list, and a `POST` that quietly deletes another resource is a
   surprise. PATCH on the role can come later if the UI needs it.
5. **Organization scope assignments through the API.** B4 said `/roleAssignment` also takes
   organization scope with `org:manage` (an Org Admin making someone a Support Agent). **Recommended:
   board scope only in this increment**, with organization and platform scope arriving with
   administration. It keeps the increment near the guardrail, the demo does not need it, and the
   demo users already get their organization roles from `DemoUsers`. This narrows an approved line.
6. **Who sees and removes a board's shares.** Anyone who may read the board sees who it is shared
   with; removing a share needs `board:share`, except that a person may always remove their own
   (leave a board). The alternative is that only people with `board:share` see the list.
   **Recommended: readers see the list, and people can leave**, the way shared documents usually
   work. Seeing who else has a board reveals no board you could not already see.

Carried forward unchanged: another organization's board, user, or assignment is `404` (decision 6
of SPEC-INC-01c); a board you cannot read in your own organization is `404`, and `403` is only for
a board you can read but may not change this way (decision 3 of SPEC-INC-01c2); a board is seen
only by its owner, the people it is shared with, and organization and platform admins and agents
as their roles allow, with sharing inside one organization (decision 7 of SPEC-INC-01c); the
board's owner field gives its creator Owner permissions (decision 2 of SPEC-INC-01c2); board roles
are looked up per board, not carried on the `Actor` (decision 4 of SPEC-INC-01c2); the demo users
as INC-01c2 left them (Alice and Carol Org Admins, Bob no role, Dave Support Agent), chosen so this
demo can show Bob reaching a board only once it is shared.

## Amendments made during the build (2026-12-20)

Recorded here so the spec matches what was built; each is in the INC-01c3 report.

1. **The event carries the scope, not the type:** `ProtectedResourceRemoved(Scope scope, String id)`,
   so the listener removes `revokeAllOn(scope, id)` with no test on a type name.
2. **`ScopedResources` gains `href(id)`,** so an assignment's `scope` reference carries the board's
   `href` without identity knowing the board module's paths. Both board adapters implement it.
3. **`RoleAssignment` stays the value of what is assigned;** the stored form with its id and
   `created` is a new record, `RoleAssignmentRecord`, so no existing caller changed. `assign`
   now returns it.
4. **Services sit beside the controllers** in `identity.internal.web` (`SharingService`, and
   `IdentityDirectory` for `/user` and `/role`), with `AlreadySharedException`; there is no
   `RemovedResourceListener` test of its own: `SharingApiTest.deletingABoardRemovesItsShares` and
   the store contract's `revokingAllOnAScopeLeavesOtherScopesAlone` cover it on both profiles.
5. **Migration V4's test** lives in `JdbcRoleAssignmentStoreTest`: it migrates a fresh schema to
   V3, adds an assignment, then migrates to V4 and finds it with an id.
6. **`HttpFileTest` replays both walkthroughs,** and reads array steps in references
   (`{{found.response.body.$[0].id}}`), which `sharing.http` needs to take Bob's id from `/user`.
7. **A request body is checked before the board is:** a malformed share is `400` even for a board
   the caller cannot see, because the body names no board until it is valid.
