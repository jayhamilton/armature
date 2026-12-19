# Security

Who may do what decides which links appear, and therefore what every client, human or agent, can do.

Will hold the generated permissions matrix ([ADR-0011](../adr/0011-own-oidc-issuer.md)), with roles
and `AccessPolicy` in INC-01c2.

## What INC-01c protects

| Path | Needs | Why |
| --- | --- | --- |
| `/board/**`, `/gadgetInstance/**` | A browser session (sign in through the issuer) or a bearer token from this issuer with audience `armature` | Boards belong to an organization ([ADR-0022](../adr/0022-organizations-as-tenants.md)) |
| `/oauth2/**`, `/.well-known/**`, `/userinfo`, `/login` | The issuer's own rules | Armature's authorization server |
| `/api/agent/chat`, `/api/endpoints`, `/sse`, `/mcp/message`, `/help/**`, `/openapi`, `/swagger-ui.html`, `/actuator/health`, `/actuator/info`, `/hello` | Nothing yet | The hosts use these today and cannot sign in until INC-01d; MCP clients get tokens in INC-07 (SPEC-INC-01c, decision 4) |

- Cookie sessions get CSRF protection on changes (token in the `XSRF-TOKEN` cookie, sent back in
  `X-XSRF-TOKEN`); bearer requests do not need it.
- Refusals are problems: `authentication-required` (401, with `WWW-Authenticate: Bearer`) and,
  for addresses the firewall refuses, `invalid-request` (400). A missing CSRF token is still
  Spring Security's plain `403` until `not-permitted` arrives in INC-01c2.
- Demo users (`alice@example.com`, `bob@example.com`, `carol@globex.example`, password
  `armature-demo`) are on by default. Set `armature.identity.demo-users.enabled=false`, and a real
  `ARMATURE_BFF_SECRET`, for anything but a demo.
- The issuer's signing key is generated at startup, so tokens and sessions end with the process.
