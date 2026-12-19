# SPEC-INC-01c: Board resources, part 3 (identity, tenants, roles, sharing)

Status: **approved by the owner on 2026-12-19** with the eight recommended decisions ("Build part
A"). Part A (INC-01c) was built on the same day; the amendments made during the build are listed at
the end. Part B (INC-01c2) waits for its own short spec and approval.
Branch for the build: `inc/01c-identity`, from `main` at `9066f42` (INC-01b merged, PR #11).

## Goal

Give every request a "who". After this increment a board belongs to an organization and to the
person who made it, nobody reaches the board API without signing in, and a second person sees a
board only once it has been shared with them. Sign in is standard OIDC from Armature's own
authorization server, so an enterprise provider such as Microsoft Entra can replace it later with
configuration and one adapter (ADR-0011).

## Vision outcome served

**Deliver anywhere.** 01a gave a board an `href`, 01b made it durable and safe to edit from two
places. A board that follows you from laptop to phone has to follow *you*: the same person signed
in on both devices, and nobody else unless invited. This is also the ground floor for **No
assumptions** in INC-02, where `AccessPolicy` decides which links appear, and for agents acting
as the user (INC-03, INC-07, INC-08).

## Demo at the end

Alice signs in through the browser and creates a board. Bob, in the same organization, lists
boards and does not see it. Alice shares it with Bob as a Viewer; Bob now reads it, and his PATCH
gets `403 not-permitted`. Carol, in another organization, gets `404` for the same `href`. A request
with no session or token gets `401 authentication-required`. Every step is in the `.http`
walkthrough.

## Entry criteria (status)

- `inc/01b-board-persistence` merged (done, PR #11, `9066f42`).
- CI green on GitHub for the backend (Linux with the PostgreSQL tests, Windows without) and docs:
  **to confirm** before the build starts. The 01b pull request's checks were green when it merged.
- The 01b report's open items are accepted as written (size over the guardrail, `/openapi` path
  change, filters in memory).
- **Owner decisions needed:** the eight at the end, above all Decision 1 (split in two).

## How the plan's INC-01c is split (Decision 1)

The plan's 01c scope (identity module, own authorization server, BFF login, users, tenants, roles,
permissions, assignments, `ActorResolver`, `AccessPolicy`, the matrix test, two problem types,
sharing) is roughly 3,000 changed lines. The plan's guardrail 6 says to split anything over about
1,500. This spec describes all of it, so the design is reviewed once, and builds it as two
increments with their own pull request and report:

| Inc | Scope | Demo |
| --- | --- | --- |
| **01c** (part A) | `identity` module; authorization server (issuer, discovery, JWKS, authorization code with PKCE, device authorization); BFF sign in with a session cookie; bearer tokens on the resource server; users and organizations; `Actor` and `ActorResolver`; boards gain an organization and an owner; tenant isolation; `authentication-required` problem | Anonymous gets 401; Alice and Carol (two organizations) each see only their own organization's boards |
| **01c2** (part B) | `permission`, `role`, `role_permission`, `role_assignment`, `external_role_mapping`; `AccessPolicy` and method security; authorization matrix test and `docs/security/permissions.md`; `not-permitted` problem; `/role`, `/roleAssignment`, `/user` resources; sharing as a board scoped assignment | A second user sees a board only after it is shared |

01c2 keeps a letter suffix so that 01d stays the local first UI that every earlier report already
points to. Its spec will be a short file that refers back to part B of this one.

## Scope, part A (INC-01c): who is calling

### A1. `identity` module (new Spring Modulith application module)

- Public API: `Actor` (value object: user id, organization id, display name, roles, which arrive
  empty until 01c2), `ActorResolver` (secondary port: authenticated principal in, `Actor` out),
  `CurrentActor` (resolves the actor for the request from Spring Security's context; a controller
  method argument resolver so controllers take an `Actor` parameter).
- `internal`: the authorization server configuration, the security filter chains, the user and
  organization stores and their adapters, the demo seeder. No other module may reach it
  (`ModularityTest`).
- `ActorResolver` adapter now: `LocalActorResolver`, reading the user and organization from the
  identity store. The second adapter (Entra, mapping `oid`, `tid`, and `roles` through
  `external_role_mapping`) is scheduled by the plan, which justifies the port; a
  `ActorResolverContract` test suite is written now so the second adapter must pass it.
- Teaching tags: `ActorResolver` carries `@DesignPattern(ADAPTER)` and
  `@SolidPrinciple(DEPENDENCY_INVERSION)` with the usual Javadoc headings; `docs/patterns/adapter.md`
  gains a short section.

### A2. Armature's own authorization server (ADR-0011)

- Spring Security 7's built in OAuth2 authorization server, in the same process as armature-ms,
  with the issuer at the backend's own origin (`armature.identity.issuer`, default
  `http://localhost:8080`).
- Published: `/.well-known/openid-configuration`, `/oauth2/jwks`, `/oauth2/authorize`,
  `/oauth2/token`, `/oauth2/device_authorization`, `/userinfo`. These are the standard's own paths,
  so `ApiPathTest` (which checks Armature's controllers) is unaffected.
- Grants: authorization code with PKCE; device authorization (Decision 8); refresh tokens. No
  implicit grant, no password grant (both removed in OAuth 2.1).
- Two registered clients, configured in properties: `armature-bff` (confidential, authorization
  code with PKCE, used by the backend itself to sign the browser in) and `armature-cli` (public,
  device authorization and authorization code with PKCE, for the `.http` walkthrough, curl, and
  later MCP clients).
- Access tokens are signed JWTs with `sub` (user id), `org` (organization id), and `aud`. The
  signing key is an RSA key generated at startup, so tokens do not survive a restart; durable key
  management is INC-10 (production shape) and is listed under Not done.
- Sign in page: Spring Security's generated form login page, styled only by its defaults. The
  hosts' own sign in screens are INC-01d.
- Users' passwords are hashed with Spring Security's `DelegatingPasswordEncoder` (bcrypt).

### A3. BFF sign in and bearer tokens

- Browser: `oauth2Login` against the local issuer, producing an HttpOnly, `SameSite=Lax` session
  cookie (the cookie that will also authenticate the SSE stream). CSRF protection stays on for
  cookie authenticated requests, with the token in a readable cookie so the hosts can send it in
  01d. `/logout` ends the session.
- Everything else: the resource server validates bearer JWTs by issuer and audience. Requests that
  carry a bearer token are not CSRF checked.
- Which paths need sign in is Decision 4.

### A4. Users and organizations

- Flyway `V2__identity.sql` (on the `postgres` profile): `organization` (`id`, `name`),
  `user_account` (`id`, `organization_id`, `email` unique, `display_name`, `password_hash`,
  `enabled`, timestamps). One organization per user for now (Decision 2 covers why that is enough).
- Two adapters behind one small port, `IdentityStore` (find user by email or id, find
  organization, save): in memory (the default profile) and Spring Data JDBC (the `postgres`
  profile), both passing `IdentityStoreContract`. See Decision 2.
- Where users come from: Decision 3.

### A5. Boards gain an organization and an owner

- `Board` gains `organizationId` and `ownerId`, set by `BoardService.create(actor, ...)` from the
  actor. Neither can be changed by PATCH (both are read only in the representation; a patch that
  tries gets `422 invalid-patch`, as for `id` today).
- The board representation shows them as TMF 630 style references:
  `"owner": {"id": "...", "href": "/user/...", "@referredType": "User"}` and the same for
  `organization`. The `/user/{id}` resource itself arrives in 01c2; until then the `href` is
  stable but answers 404 (listed under Not done in the report).
- `BoardRepository` gains `findAllInOrganization(organizationId)`; `findAll` stays for internal
  use. Both adapters implement it; `BoardRepositoryContract` gains cases for it.
- `V2__identity.sql` adds `organization_id` (not null, foreign key) and `owner_id` (nullable,
  foreign key) to `board`, with an index on `organization_id`. Existing boards: Decision 5.
- `BoardService` takes the `Actor` on every call and only finds boards in the actor's
  organization. A board in another organization is answered as not found (Decision 6). The agent
  module's board snapshot store is unchanged (it does not read board resources yet).

### A6. Problem type `authentication-required`

- Through `armature-add-problem-type`: `authentication-required` (401,
  `ARM-AUTH-401-AUTHENTICATION-REQUIRED`), help page, producing test. Spring Security's
  `AuthenticationEntryPoint` writes it with `ProblemBuilder`, and adds the standard
  `WWW-Authenticate: Bearer` header for token clients. A browser navigation (asks for HTML) is
  redirected to sign in instead.

## Scope, part B (INC-01c2): what the caller may do

### B1. Roles and permissions in PostgreSQL (and in memory)

- Flyway `V3__authorization.sql`: `permission`, `role` (with `scope_type`), `role_permission`,
  `role_assignment` (`user_id`, `role_id`, `scope_type`, `scope_id`), and `external_role_mapping`
  (created empty). Permissions and roles are seeded by the migration, exactly as the plan lists
  them:
  - Permissions: `board:read`, `board:edit`, `board:publish`, `board:lock`, `board:share`,
    `board:archive`, `agent:compose`, `answer:pin`, `capability:manage`, `org:manage`,
    `audit:read`.
  - Board scope: Viewer (`board:read`), Editor (Viewer plus `board:edit`), Owner (every `board:*`).
  - Organization scope: Org Admin (every `board:*` on every board in the organization, plus
    `org:manage`, `audit:read`), Support Agent (`board:read` on every board in the organization,
    `audit:read`).
  - Platform scope: Capability Admin (`capability:manage`), Platform Admin (everything).
  - `agent:compose` and `answer:pin` are seeded and granted to Editor and Owner, but nothing checks
    them until INC-03 and INC-05.
- The in memory profile gets the same seed from one shared definition, so both adapters pass one
  `RoleAssignmentStoreContract`.
- Creating a board assigns its creator Owner at board scope, in the same call.

### B2. `AccessPolicy`

- `AccessPolicy.permits(actor, permission, resource)` answers from the actor's assignments at the
  matching scope (board, then organization, then platform) plus the tenant rule (an actor never
  reaches another organization's resource, whatever its roles, except Platform Admin).
- Built from small `Specification` rules combined with `allOf` and `anyOf`, reusing the shape
  the `tmf` module already teaches (Strategy and Specification, per the plan's teaching note).
  It is the identity module's published API, not a port: one implementation, as the plan says
  ("Unchanged; it never sees where roles came from").
- Lifecycle rules (no edit while `LOCKED`, nothing but read while `ARCHIVED`) arrive with the
  board lifecycle's API in INC-02; the policy takes the board's state now so that INC-02 adds
  rules without changing its signature.
- API enforcement: method security on `BoardService` (`@PreAuthorize("hasPermission(#id, 'Board',
  'board:edit')")`) through a `PermissionEvaluator` that delegates to `AccessPolicy`. Listing
  boards filters by `board:read`. HAL links gated by the policy are INC-02.

### B3. Problem type `not-permitted`

- `not-permitted` (403, `ARM-AUTH-403-NOT-PERMITTED`), help page, producing test, written by an
  `AccessDeniedHandler` through `ProblemBuilder`. Its `detail` names the missing permission, never
  the roles the actor lacks.

### B4. Sharing and the identity resources

- `/roleAssignment` (TMF 630 shaped, through `armature-add-rest-resource`): `POST` to share
  (`{"user": {"id": "..."}, "role": {"id": "board-viewer"}, "scope": {"@referredType": "Board",
  "id": "..."}}`), `GET` list with filters (`scope.id=...`), `GET` one, `DELETE` to unshare.
  Allowed with `board:share` on that board for board scope, `org:manage` for organization scope.
  Sharing stays inside the organization (Decision 7).
- `/role`: read only list and single role, with its permissions.
- `/user`: read only list (filterable by `email`) and single user, inside the actor's
  organization, so a sharer can find whom to share with. Completes the `href` 01c's board
  representation already gives the owner.
- To check a board scoped assignment, identity asks "which organization owns board X?" through a
  small interface it owns (`ScopedResources`), implemented by the board module, so the module
  dependency still points from board to identity (Dependency inversion, a teaching note).
- Removing a board removes its board scoped assignments through a plain Spring application event
  (`BoardRemoved`) that the identity module listens for. INC-02 moves it into the JDBC event
  publication registry with the other domain events.

### B5. Authorization matrix test

- `AuthorizationMatrixTest`: table driven, role by permission by scope (and by board state once
  INC-02 adds lifecycle rules), against `AccessPolicy`, plus cross tenant cases for every role.
  It writes `docs/security/permissions.md`, and fails when the committed file is stale (the same
  way the pattern catalog works).

## Out of scope (and where it goes)

- The hosts signing in, sending the session cookie and CSRF token, and showing who is signed in:
  INC-01d, with the local first sync. The hosts keep working as today (Decision 4).
- HAL links gated by `AccessPolicy`, the root resource's global affordances, and lifecycle rules
  in the policy: INC-02.
- Agents acting as the user and tool lists filtered by the policy: INC-03 (assistant), INC-07
  (MCP, including bearer tokens on the MCP server's endpoints), INC-08 (A2A delegated claims).
- Microsoft Entra or any external provider, and the `external_role_mapping` adapter: later, when
  the plan's open question on a production provider is answered.
- Durable signing keys, key rotation, account lockout, password reset, sign up, and user
  administration screens: INC-10 (production shape) or later.
- A person in more than one organization, and sharing across organizations (Decisions 2 and 7).

## Files and modules touched

| Area | Files |
| --- | --- |
| Backend, identity (new) | `identity/package-info.java`, `Actor`, `ActorResolver`, `CurrentActor`, `AccessPolicy` (B), `ScopedResources` (B), `internal/*` (authorization server and filter chain configuration, `LocalActorResolver`, `IdentityStore` and its two adapters, `RoleAssignmentStore` and its two adapters (B), `DemoIdentitySeeder`, problem writing entry point and access denied handler), `internal/web/*` for `/roleAssignment`, `/role`, `/user` (B) |
| Backend, board | `Board`, `BoardService` (actor on every call), `BoardRepository` and both adapters (`findAllInOrganization`), `BoardRepresentations` (owner, organization), the three controllers (`Actor` parameter), `BoardScopedResources` (B), `BoardRemoved` (B) |
| Backend, problem | `ProblemType` (two entries) |
| Backend, build | `pom.xml` (Spring Boot 4 starters for Spring Security, its OAuth2 authorization server, OAuth2 client, and OAuth2 resource server; `spring-security-test`; exact artifact names confirmed at build time, all covered by the dependency policy's Spring Security 7 row), `application.properties`, `application-postgres.properties`, `db/migration/V2__identity.sql`, `V3__authorization.sql` (B), `config/CorsConfig` (explicit origins once credentials are involved) |
| Backend, tests | `ActorResolverContract`, `IdentityStoreContract` and both adapter tests, `BoardRepositoryContract` (new cases), `AuthenticationApiTest`, `TenantIsolationApiTest`, `SignInFlowTest` (authorization code with PKCE and device authorization end to end), `ProblemCatalogTest` coverage, existing board API tests signing in through `spring-security-test`; in B: `RoleAssignmentStoreContract`, `AccessPolicyTest`, `AuthorizationMatrixTest`, `SharingApiTest`, `RoleAndUserApiTest` |
| HTTP | `backend/http/board-resources.http` (signs in first), new `backend/http/sharing.http` (B) |
| Docs | ADR-0022 (tenancy), ADR-0023 (device authorization for command line and agent clients), ADR-0011 status note ("implemented in INC-01c"), `docs/help/problems/{authentication-required,not-permitted}.md`, C4 container and armature-ms component views (identity module, authorization server), sequences `sign-in-bff.puml` and `share-a-board.puml` (B), module diagrams, `docs/security/README.md` and generated `permissions.md` (B), `docs/api/tmf630-conformance.md` (references), dependency audit, `backend/README.md` (signing in, demo users) |
| Reports | `docs/increments/INC-01c.md`, and `INC-01c2.md` for part B |

## Tests and checks that gate completion

- `cd backend && ./mvnw -q test` passes, including `ModularityTest` (identity's `internal` is not
  reached from outside), `PatternCatalogTest`, `ProblemCatalogTest`, `ApiPathTest`,
  `HttpFileTest`, and the ArchUnit rules.
- Both `IdentityStore` adapters pass their contract; the PostgreSQL run is on Linux with Docker,
  and the report says which platform ran it.
- Every board resource refuses an anonymous request with the `authentication-required` problem,
  and a request from another organization with `404`.
- The authorization code with PKCE flow and the device authorization flow each run end to end in
  a test, and the token they produce is accepted by the board API.
- Part B: every row of the matrix has a test; sharing, unsharing, and a refused PATCH from a Viewer
  are in the walkthrough and pass.
- Both hosts still build and pass their conformance suites.
- Docs workflow: diagrams up to date, `check-svg.sh` passes.

## Size estimate

Part A (01c): about 750 lines of production Java, SQL, and properties, 650 of tests, 350 of docs
and help pages. Part B (01c2): about 650 production, 650 tests, 300 docs. Each part is near the
guardrail when tests count, and the whole is about 3,350. If part A runs clearly past 2,000, I
stop and propose moving the device authorization grant (and its ADR) into 01c2.

## Decisions for the owner

1. **Split.** Build this as two increments, **01c (sign in and tenants)** and **01c2 (roles,
   `AccessPolicy`, sharing)**, each with its own pull request and report, or as one increment of
   about 3,350 lines. **Recommended: two increments**, because the plan's guardrail says to split
   anything this size, and part A is useful and demoable on its own.
2. **Identity on the in memory profile.** Run identity on both profiles, with an in memory
   `IdentityStore` (and in 01c2 an in memory `RoleAssignmentStore`) passing the same contracts as
   the PostgreSQL adapters; or require the `postgres` profile for identity and leave the in memory
   profile open as today. **Recommended: both profiles**, so the zero setup demo still shows sign in
   and sharing, and the stores get the second adapter that justifies their port. One organization
   per user is enough for every demo in the plan, so multi organization membership waits.
3. **Where the first users come from.** Demo users created at startup by a `DemoIdentitySeeder`
   from properties (Alice and Bob in "Acme", Carol in "Globex", one shared demo password), only on
   a `demo` profile that is on by default and must be switched off for anything real; or seed them
   in a Flyway migration; or build sign up now. **Recommended: the seeder on a `demo` profile**,
   because a password in a migration would reach every database, and sign up is not in the plan.
4. **Which paths need sign in now.** The board resources (and in 01c2 the identity resources)
   require sign in. `/api/agent/chat`, `/api/endpoints`, the MCP server's endpoints, `/help`,
   `/openapi`, Swagger UI, and actuator health stay open until the hosts can sign in (01d) and MCP
   clients get tokens (INC-07). The other choice is to lock everything now and break both hosts'
   assistant panels until 01d. **Recommended: board and identity resources only**, with the open
   paths listed in the report and the security README, so nothing that works today stops working.
5. **Boards that already exist** in a PostgreSQL database when `V2` runs. Give them to an
   organization named "Default" that the migration creates, with no owner (in 01c2 its Org Admin
   can see and share them); or delete them; or leave them without an organization and visible to
   everyone. **Recommended: the "Default" organization**, because nothing is lost and no board ends
   up readable by everyone. The demo seeder makes Alice the Default organization's admin.
6. **What another organization sees.** Answer a request for another organization's board with
   `404 resource-not-found`, the same as a board that does not exist, or with
   `403 not-permitted`. **Recommended: 404**, so board ids do not reveal which boards exist in other
   organizations. `403` stays for the same organization, where the person knows the board exists.
7. **Who sees a board inside an organization (01c2).** Only its owner, the people it is shared
   with, Org Admins, and Support Agents; or every member of the organization as a Viewer by
   default. Also: sharing only inside the organization, or across organizations too.
   **Recommended: owner and shared only, and sharing inside the organization only**, because that
   is the plan's demo ("a second user sees a board only after it is shared"), and cross
   organization sharing needs guest accounts that no increment schedules yet.
8. **How the `.http` walkthrough, curl, and later agent clients sign in.** The OAuth device
   authorization grant on the public `armature-cli` client: the walkthrough's first request gets a
   short code, you approve it in the browser, the next request gets a token. Or a bearer token you
   copy from the browser session by hand, or a development only shortcut that issues tokens without
   signing in. **Recommended: device authorization**, because it is standard OAuth 2.1, is built
   into Spring Security's authorization server, needs no shortcut that could leak into production,
   and is the same flow a command line MCP client will use in INC-07. `HttpFileTest` approves the
   code itself through a signed in test session.

## Amendments made during the build of part A (2026-12-19, for review)

Recorded here so the spec matches what was built; each is in the INC-01c report.

1. **Demo users by property, not by profile.** `armature.identity.demo-users.enabled` (on by
   default) switches the `DemoUsers` seeder, because a `demo` profile on by default would be
   switched off by `-Dspring-boot.run.profiles=postgres`. Same intent as decision 3.
2. **Alice and Bob are in the Default organization** (not "Acme"), so the boards migration V2
   gives to Default stay reachable in 01c; Carol is in Globex.
3. **`CurrentActor` is internal.** It is an argument resolver in `identity.internal`; controllers
   just declare an `Actor` parameter, and the module's public API is `Actor` and `ActorResolver`.
   springdoc is told to leave `Actor` out of the API description.
4. **References use `@type`,** like the existing gadget and row references, not `@referredType`.
   The organization reference has no `href`, because no `/organization` resource is planned.
5. **Device flow details.** Spring Security authenticates public clients only through PKCE, so
   `DeviceClientAuthentication` identifies `armature-cli` by `client_id` on the device endpoints
   (after the Spring Authorization Server device grant sample). The consent page stays on, and the
   device flow asks for scope `profile` (the issuer does not allow `openid` there).
6. **Firewall refusals are problems.** Addresses Spring Security's firewall refuses (an encoded
   slash) are now `400 invalid-request`; `HelpApiTest`'s path traversal case expected `404` before
   and now expects that.
7. **CSRF only where a cookie could be used:** changes on signed in paths (and `/logout`) that
   carry a session and no bearer token. A CSRF refusal is still Spring Security's plain `403` until
   `not-permitted` arrives in 01c2.
8. **`CorsConfig` unchanged.** The hosts do not call the board resources until 01d, which is
   when credentials and explicit origins matter.
9. **`IdentityStore`'s PostgreSQL adapter uses `JdbcClient`,** plain SQL over two small tables,
   rather than Spring Data JDBC records.
10. **Access tokens** name both the client and `armature` as audience and carry an `org` claim;
    `LocalActorResolver` still takes the organization from the store, so moving a user is
    immediate.
