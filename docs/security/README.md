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
- **Not yet:** sharing (`/roleAssignment`, `/user`, `/role`) is INC-01c3; HAL links gated by the
  policy are INC-02.

## What needs sign in (INC-01c)

| Path | Needs | Why |
| --- | --- | --- |
| `/board/**`, `/gadgetInstance/**` | A browser session (sign in through the issuer) or a bearer token from this issuer with audience `armature` | Boards belong to an organization ([ADR-0022](../adr/0022-organizations-as-tenants.md)) |
| `/oauth2/**`, `/.well-known/**`, `/userinfo`, `/login` | The issuer's own rules | Armature's authorization server |
| `/api/agent/chat`, `/api/endpoints`, `/sse`, `/mcp/message`, `/help/**`, `/openapi`, `/swagger-ui.html`, `/actuator/health`, `/actuator/info`, `/hello` | Nothing yet | The hosts use these today and cannot sign in until INC-01d; MCP clients get tokens in INC-07 (SPEC-INC-01c, decision 4) |

- Cookie sessions get CSRF protection on changes (token in the `XSRF-TOKEN` cookie, sent back in
  `X-XSRF-TOKEN`); bearer requests do not need it.
- Refusals are problems: `authentication-required` (401, with `WWW-Authenticate: Bearer`),
  `not-permitted` (403, also for a missing CSRF token), and, for addresses the firewall refuses,
  `invalid-request` (400).
- Demo users (`alice@example.com`, Org Admin, `bob@example.com`, no role, and `dave@example.com`,
  Support Agent, in Default; `carol@globex.example`, Org Admin of Globex; password
  `armature-demo`) are on by default. Set `armature.identity.demo-users.enabled=false`, and a real
  `ARMATURE_BFF_SECRET`, for anything but a demo.
- The issuer's signing key is generated at startup, so tokens and sessions end with the process.
