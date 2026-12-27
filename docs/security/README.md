# Security

Who may do what decides which links appear, and therefore what every client, human or agent, can do.

Signing in is Armature's own OIDC issuer ([ADR-0011](../adr/0011-own-oidc-issuer.md)). What a
signed in person may do is decided by `AccessPolicy` from their roles
([ADR-0024](../adr/0024-access-policy-unreadable-is-not-found.md)); the generated
[permissions matrix](permissions.md) lists every role and permission.

## Who may do what (INC-01c2)

- **Roles** bundle permissions at a scope: Viewer, Editor, and Owner on a board; Org Admin and
  Support Agent in an organization; Capability Admin and Platform Admin on the platform. The
  `Role` and `Permission` enums are the one definition; migration V3 seeds the same rows, and
  `JdbcRoleAssignmentStoreTest` fails if they differ.
- **A board's owner** (the person who created it) holds the Owner role's permissions on it by
  ownership. Boards from before identity have no owner and are reached through organization roles.
- **The tenant rule** comes first: no role reaches another organization's board, except Platform
  Admin.
- **Refusals:** a board the actor may not read is `404 resource-not-found`, the same as one that
  does not exist; one the actor may read but not change this way is `403 not-permitted`, naming
  the permission. Lists and their counts hold only what the actor may read.
- **Which operation needs which permission:** reading needs `board:read`; changing details, rows,
  or gadget instances `board:edit`; deleting a board `board:archive`. Creating a board needs only
  membership of the organization. Each is declared with `@PreAuthorize` on `BoardService`.
- **Lifecycle transitions (INC-02a):** `publish` needs `board:publish`; `lock` and `unlock`
  `board:lock`; `discard` and `archive` `board:archive`. `BoardEvent` names each event's permission,
  and `BoardService.transition` checks it with `@PreAuthorize`.
- **Links follow the policy (INC-02a):** a board's `_links` offer only what the actor may do now, by
  the same checks the operations use, so a Viewer sees `self` and nothing to act on.

## Sharing a board (INC-01c3)

Sharing is a role assignment at board scope
([ADR-0026](../adr/0026-sharing-is-a-board-scope-assignment.md)); `AccessPolicy` reads it with
the rule built in INC-01c2.

- **Who may share:** anyone with `board:share` on the board: its owner, someone shared as Owner,
  an Org Admin, or a Platform Admin. They may give Viewer, Editor, or Owner.
- **With whom:** an enabled member of the board's organization, found with `GET /user`. Anyone
  else, in another organization or nowhere, gets the same `400 invalid-request`. The owner already
  holds Owner and cannot be given a role.
- **One role per person per board:** a second share is `409 already-shared`, linking the existing
  assignment. To change someone's role, remove it and share again.
- **Who sees the shares:** anyone who may read the board. Removing a share needs `board:share`,
  except that a person may always remove their own (leave the board).
- **When the board goes:** deleting it removes every assignment on it (identity listens for
  `ProtectedResourceRemoved`).
- Only board scope assignments go through the API for now; organization and platform roles come
  with administration.

## Agents acting for a person (INC-08b)

Another organization's agent calls Armature's A2A endpoint for a named person
([ADR-0031](../adr/0031-a2a-peers-act-for-a-person.md)):

1. The peer is registered with Armature's issuer as a confidential client, with the `client_credentials` and
   token exchange grants and the scopes it may ever be granted. Each scope is a permission code; the demo's
   `armature-peer-demo` may be granted `agent:compose`, `board:read`, `board:edit`, and `answer:pin`.
2. It gets a token of its own with client credentials, then exchanges the person's access token (`subject_token`)
   with its own as `actor_token` for a token whose `sub` is the person, `act.sub` the peer, and `scope` the scopes it
   asked for. The issuer refuses a scope the peer was not registered for (`invalid_scope`).
3. Armature resolves the person as for any token and attaches the peer (`Actor.peer`). `AccessPolicy` then grants a
   permission only when the person holds it **and** the peer was granted it (`PeerGrantRule`), in method security,
   links, and each skill's own check.

A peer's client credentials token alone names no person (401); a person's own token names no peer (403,
`delegation-required`). An A2A task is visible only to the person and peer that started it.

## The audit trail (INC-10a)

Every change asked for through the API, every refusal, and every sign in or failed sign in is recorded with who, for
which organization, and how it ended. Org Admins and Support Agents read their organization's trail at `/auditEvent`;
nobody can change it through the API. What is and is not recorded, and why: [audit.md](audit.md).

## Row level security (INC-10b)

On PostgreSQL every table that belongs to an organization has a row level security policy, and every connection
carries the organization its work is for, so a query that forgets to filter still returns only the caller's rows.
The application must connect as a role that is not a superuser: [row-level-security.md](row-level-security.md).

## The penetration test (INC-10c)

REST, MCP, A2A, and the webhooks services send were attacked on purpose, as automated tests that run in every build;
six findings were fixed and three stay with their reasons: [penetration-test.md](penetration-test.md). API answers
carry `Referrer-Policy: no-referrer`, and JSON answers a content security policy that lets them load and frame nothing.

## What needs sign in (INC-01c)

| Path | Needs | Why |
| --- | --- | --- |
| `/board/**`, `/gadgetInstance/**` | A browser session (sign in through the issuer) or a bearer token from this issuer with audience `armature` | Boards belong to an organization ([ADR-0022](../adr/0022-organizations-as-tenants.md)) |
| `/roleAssignment/**`, `/user/**`, `/role/**` | The same | Sharing happens inside one organization (INC-01c3) |
| `/boardComposition/**` | The same | A composition belongs to its author (INC-03a) |
| `/sse`, `/mcp/message` (the MCP server) | The same; an MCP client sends a bearer token | MCP authorization (INC-03c): the tools act as the token's person, through `ActingAs` and the same `AccessPolicy` |
| `/a2a` (the A2A agent) | A bearer token from this issuer that names a person and the peer agent acting for them (`act`), from a token exchange | A2A peers act for a person, capped by the scopes they were granted ([ADR-0031](../adr/0031-a2a-peers-act-for-a-person.md), INC-08b); a person's own token is `delegation-required` |
| `/oauth2/**`, `/.well-known/**`, `/userinfo`, `/login` | The issuer's own rules | Armature's authorization server; the A2A agent card, `/.well-known/agent-card.json`, is open too, since it is how a peer learns how to get a token |
| `/auditEvent` | A session or bearer token, and `audit:read` | Who did what in an organization ([audit.md](audit.md), INC-10a) |
| `/api/agent/chat` | Nothing, but it acts as whoever is signed in | Open so a host's panel keeps answering; with a session or token, the assistant's tools act as that person (INC-03b); a session needs the CSRF token |
| `/answer/**`, `/pinnedAnswer/**`, `/hub/**`, `/notification/**`, `/notificationPreference/**`, `/digest/**`, `/capability/**` | A session or bearer token; `/hub` subscriptions also need `hub:subscribe`, and changing capabilities `capability:manage` | They always needed a person; since the penetration test (INC-10c) the request rules say so too, so a refusal carries `WWW-Authenticate` and a change with the session cookie needs the CSRF token |
| `/api/endpoints` | A session or token to read; `org:manage` or `capability:manage` to change or test | An organization's endpoints are its own (INC-14c): another's are not found, and its gadgets and datasets cannot read through them. One that came with a capability is for everyone, and changes only with it. A saved credential is sent only to the scheme, host, and port it was given for; to move an endpoint elsewhere, it is entered again. In PostgreSQL credentials are encrypted ([ADR-0036](../adr/0036-bring-your-own-services.md)) |
| `/approvedHost` | A session or token, and `org:manage` or `capability:manage` | Which hosts the organization's endpoints may be on (INC-14c). Only a host whose every address is public can be approved, and that is checked again before each request (`PublicAddressesTest`, `ApprovedHostApiTest`) |
| `/dataset/**` | A session or token; to change one, having made it, or `board:edit` in its organization | A dataset belongs to an organization (INC-14b). Whoever may make one reads any address under an endpoint's with its credential, so that credential should only read what everyone may see. A path cannot leave the endpoint's address (`EndpointClientPathTest`), and the assistant's prompt gets a dataset's name and description on one line |
| `/help/**`, `/openapi`, `/swagger-ui.html`, `/actuator/health`, `/actuator/info`, `/hello` | Nothing | Public, or what the hosts read before sign in (SPEC-INC-01c, decision 4) |

- Cookie sessions get CSRF protection on changes (token in the `XSRF-TOKEN` cookie, sent back in
  `X-XSRF-TOKEN`); bearer requests do not need it. Every request that comes with a session sets the
  cookie (INC-01d3), so a web host has the token before its first change.
- **Web hosts sign in through their own address (INC-01d3).** A host's dev server passes the board
  resources, `/oauth2/authorization/**`, `/login/oauth2/**`, `/logout`, and `/help/problems/**` to
  the backend, so the session and CSRF cookies are first party and no CORS credentials are needed.
  The issuer sends the browser back only to addresses it knows: the backend's own and
  `armature.identity.web-redirect-uris` (`ARMATURE_WEB_REDIRECT_URIS`; by default React's 4200 and
  4173 and Angular's 4300 on localhost). A deployment sets it to where its hosts are served.
- **Protected resource metadata (RFC 9728, INC-03c).** `/.well-known/oauth-protected-resource` names
  Armature's issuer as the authorization server, and every 401 carries
  `WWW-Authenticate: Bearer resource_metadata="<that address>"`, so an MCP client (or any other) learns
  where to get a token, as MCP authorization asks.
- Refusals are problems: `authentication-required` (401, with `WWW-Authenticate: Bearer`),
  `not-permitted` (403, also for a missing CSRF token), and, for addresses the firewall refuses,
  `invalid-request` (400).
- Demo users (`alice@example.com`, Org Admin, `bob@example.com`, no role of his own, `dave@example.com`,
  Support Agent, and `erin@example.com`, Capability Admin (a platform role), in Default; `carol@globex.example`, Org Admin of Globex; password
  `armature-demo`) are on by default. Set `armature.identity.demo-users.enabled=false`, and a real
  `ARMATURE_BFF_SECRET`, for anything but a demo.
- The issuer's signing key is generated at startup, so tokens and sessions end with the process.
