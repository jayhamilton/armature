# INC-01c: Board resources, part 3a (sign in and tenants)

Spec: [`.work/specs/SPEC-INC-01c.md`](../../.work/specs/SPEC-INC-01c.md), approved on 2026-12-19
with the eight recommended decisions; this is its part A. The build amendments are listed at the
spec's end. Branch: `inc/01c-identity`, from `main` at `9066f42` (INC-01b merged, PR #11).

## 1. Goal and vision link

Give every request a "who". Nobody reaches the board resources without signing in, every board
belongs to an organization and to the person who made it, and a person only ever sees their own
organization's boards. Sign in is standard OIDC from Armature's own authorization server, so an
enterprise provider can replace it later with configuration and one adapter (ADR-0011). Serves
**Deliver anywhere**: a board that follows you from laptop to phone has to follow *you*. It is
also the ground floor for 01c2 (roles and sharing) and for agents acting as the user (INC-03,
INC-07, INC-08).

## 2. What was built

### The `identity` module (new)

| Piece | Contents |
| --- | --- |
| [`Actor`](../../backend/src/main/java/com/addf/backend/armature/identity/Actor.java), [`ActorResolver`](../../backend/src/main/java/com/addf/backend/armature/identity/ActorResolver.java) | The module's whole public API: who is calling, in which organization, and the port that turns any provider's claims into that. `LocalActorResolver` answers for Armature's own issuer from the identity store |
| [`IdentitySecurityConfiguration`](../../backend/src/main/java/com/addf/backend/armature/identity/internal/IdentitySecurityConfiguration.java) | Two filter chains. The issuer: Spring Security 7's authorization server (discovery, JWKS, authorization code with PKCE, device authorization, tokens, userinfo) with its sign in form, keeping its session under its own key as if it were another server. Armature: an OIDC client (the browser's HttpOnly session) and resource server (bearer tokens checked for signature, issuer, audience `armature`, expiry) |
| `IdentityStore` with `InMemoryIdentityStore` and `JdbcIdentityStore` | Users and organizations; in memory on the default profile, PostgreSQL on `postgres` (migration `V2__identity.sql`), one contract |
| `CurrentActorArgumentResolver` | Controllers declare an `Actor` parameter and get the signed in actor; they never touch Spring Security's types |
| `ProblemAuthenticationEntryPoint` | A request that is not signed in gets the `authentication-required` problem through `ProblemAdvice` (with `WWW-Authenticate: Bearer`); a browser is sent to sign in instead |
| `DeviceClientAuthentication` | Lets the public `armature-cli` client use the device flow, which Spring Security otherwise allows public clients only through PKCE |
| `DemoUsers` | Alice and Bob (Default organization) and Carol (Globex), password `armature-demo`, on by default; `armature.identity.demo-users.enabled=false` turns them off |

### Boards gain an organization and an owner

- [`Ownership`](../../backend/src/main/java/com/addf/backend/armature/board/Ownership.java) on the
  `Board` aggregate: organization and creator, set at creation, never patchable.
- Every `BoardService` call takes the `Actor`. Lists show the actor's organization only; another
  organization's board, row, or gadget instance is `404 resource-not-found`, the same as one that
  does not exist (ADR-0022).
- `BoardRepository.findAllInOrganization` in both adapters, with two new contract cases.
- Migration V2: `organization` (with `Default`), `user_account`, and `board.organization_id` and
  `owner_id`. Boards that existed before go to Default with no owner.
- Representations carry `owner` (`id`, `href: /user/{id}`, `@type: User`) and `organization`
  (`id`, `@type: Organization`).

### Problems

- `authentication-required` (401, `ARM-AUTH-401-AUTHENTICATION-REQUIRED`) with its help page and
  producing test.
- Addresses Spring Security's firewall refuses (an encoded slash) are `400 invalid-request`.

### Walkthrough

`backend/http/board-resources.http` now starts with an anonymous request (`401`), then signs in
with the device flow; every board request sends the token. Near the end Carol signs in and gets
`404` for Alice's board. `HttpFileTest` confirms the device code itself (`# @approve-device`).

### Patterns introduced

Adapter, a second time: `ActorResolver` and `IdentityStore`, each with a contract suite. The
pattern page has a new section; the catalog regenerated.

## 3. Diagrams changed

| Diagram | Change |
| --- | --- |
| [C4 container (current)](../architecture/c4/container-current.svg) | armature-ms is also the OIDC issuer; browser sign in and the device flow as relationships; PostgreSQL holds users and organizations |
| [Sign in from a browser](../architecture/sequences/sign-in-bff.svg) (new) | The backend for frontend flow end to end, and the device flow in a note |
| [Modules](../architecture/modules/components.svg), [identity](../architecture/modules/module-identity.svg) (new), [board](../architecture/modules/module-board.svg) | Regenerated by `ModuleDocumentationTest`: the new module, and board depending on it |

## 4. Decisions

- [ADR-0022](../adr/0022-organizations-as-tenants.md): organizations as tenants; another tenant's
  board is not found (spec decisions 2, 5, 6).
- [ADR-0023](../adr/0023-device-authorization-for-command-line-clients.md): the device flow for
  the walkthrough, scripts, and command line agents (decision 8).
- ADR-0011 notes what is now implemented.
- Decision 4 (only board resources need sign in): see the table in
  [`docs/security/README.md`](../security/README.md).

## 5. Evidence

`cd backend && ./mvnw test` on Linux with Docker: **192 tests, 0 failures, 0 skipped**
(160 before), the PostgreSQL tests included. `docs/architecture/check-svg.sh`: all 25 diagrams up
to date.

| Test | Shows |
| --- | --- |
| `AuthenticationApiTest` (5) | Anonymous requests to every board resource get the `authentication-required` problem with `WWW-Authenticate: Bearer`; a tampered token says `invalid_token`; a browser is sent to sign in; the hosts' paths stay open; the issuer publishes discovery and keys |
| `BrowserSignInTest` | Over real HTTP: a browser is sent to sign in, the backend runs authorization code with PKCE (`code_challenge_method=S256` checked) against its own issuer, and the session cookie it gets back reads the boards |
| `SignInFlowTest` | The device flow end to end: code, confirmation on the consent page, token; the board API accepts it and records Bob as the owner |
| `TenantIsolationApiTest` (5) | Owner and organization on a new board; Bob (same organization) reads and lists it; Carol (Globex) neither lists nor finds the board, its rows, or its gadget, and cannot change or delete them; owner and organization cannot be patched |
| `IdentityStoreContract` in memory and on PostgreSQL (6 each), `LocalActorResolverTest` via `ActorResolverContract` (3) | Both stores behave the same; unknown and disabled users resolve to nobody; the organization comes from the store, not the token |
| `BoardRepositoryContract` (2 new, both adapters) | One organization's boards, oldest first; ownership reads back |
| `BoardsSurviveARestartTest` | Now also: the demo users are the same people after a restart |
| `HttpFileTest` | The walkthrough, signing in twice with the device flow, passes |
| `HelpApiTest` (changed) | The path traversal case is now `400 invalid-request` from the firewall |

Demo script: `cd backend && ./mvnw spring-boot:run`, open `http://localhost:8080/board` in a
browser and sign in as `alice@example.com` (`armature-demo`); then run the `.http` walkthrough.

## 6. Not done and why

- **Roles, `AccessPolicy`, sharing, `not-permitted`, the matrix test:** INC-01c2, as decided. Until
  then every member of an organization sees and changes every board in it.
- **Hosts do not sign in** (INC-01d). They keep working because `/api/agent/chat`,
  `/api/endpoints`, and the MCP endpoints stay open (decision 4); `CorsConfig` is unchanged.
- **`/user/{id}`** is the owner reference's `href` but answers `404` until 01c2 adds the resource.
- **CSRF refusals are a plain `403`** from Spring Security, not a problem, until `not-permitted`
  exists. Only cookie sessions changing board resources can meet one.
- **Signing key generated at startup:** tokens and browser sessions end when the process stops.
  Durable keys and rotation are INC-10.
- **The issuer's pages are Spring Security's defaults** (sign in, device consent). The consent page
  loads Bootstrap from a CDN.
- **No refresh tokens for `armature-cli`;** a terminal signs in again when its token expires.
- **Demo users are on by default.** Anything but a demo must set
  `armature.identity.demo-users.enabled=false` and a real `ARMATURE_BFF_SECRET`.
- **CI not run on GitHub yet.** Everything above ran locally on Linux; the Windows job leaves out
  the PostgreSQL tests as before.
- **Size: over the guardrail.** About 2,500 changed lines excluding SVG: 1,093 production Java
  (758 of it the identity module, much of that teaching Javadoc), 73 SQL and properties, 722
  tests, 287 docs and help pages, 81 walkthrough, and about 300 the spec itself. The spec
  estimated 1,750 for part A and said I would stop past 2,000 and propose moving the device flow
  into 01c2. I did not stop; the device flow is about 120 production lines plus its ADR and tests,
  and can still be split into its own pull request if you prefer.

## 7. Next increment's entry criteria

INC-01c2 (roles, `AccessPolicy`, sharing) can start when:

- This branch is reviewed and merged, and CI is green on GitHub for the backend (Linux and
  Windows) and docs.
- Its short spec (part B of SPEC-INC-01c, plus anything this report changes) is approved.
- It covers: V3 with permissions and roles seeded as the plan lists them; Owner assigned on
  create; `AccessPolicy` and method security; the matrix test writing
  `docs/security/permissions.md`; `not-permitted` (also for CSRF refusals); `/roleAssignment`,
  `/role`, `/user`; `BoardRemoved` cleaning up assignments; Alice as the Default organization's
  admin in the demo users.
