---
title: Identity and access
description: How people and agents sign in, and how AccessPolicy decides what they may do.
topic: concept
---

# Identity and access

Armature runs its **own OpenID Connect issuer** (Spring Security's authorization server), so no outside identity
provider is needed to start. Discovery is at `/.well-known/openid-configuration`.

A browser signs in like this:

[![Signing in from a browser against Armature's own issuer](../../architecture/sequences/sign-in-bff.svg)](../../architecture/sequences/sign-in-bff.svg)

| Client | Signs in with | Sends |
| --- | --- | --- |
| A web host | The browser is sent to `/oauth2/authorization/armature`; the backend keeps the tokens (backend for frontend) | The session cookie, plus the `XSRF-TOKEN` cookie's value as `X-XSRF-TOKEN` on changes |
| A command line or script | The device flow (RFC 8628) | `Authorization: Bearer <token>` |
| An MCP client or peer agent | A token from the same issuer (`/.well-known/oauth-protected-resource` says which) | `Authorization: Bearer <token>` |

A controller method that needs the caller declares an `Actor` parameter. Everything else is `AccessPolicy`.

## Roles, scopes, permissions

A **role** bundles **permissions** at a **scope**: a board (Viewer, Editor, Owner), an organization (Org Admin,
Support Agent), or the platform (Capability Admin, Platform Admin). Sharing a board is a role assignment at board
scope. The [permissions matrix](https://github.com/jayhamilton/armature/blob/main/docs/security/permissions.md) is generated from `AccessPolicy` itself.

Sharing a board, and what the other person may then do:

[![Alice shares a board with Bob as a Viewer](../../architecture/sequences/share-a-board.svg)](../../architecture/sequences/share-a-board.svg)

- A board in another organization answers `404`, never `403`, so its existence does not leak.
- A board you may read but not change in that way answers `403 not-permitted`.
- The same decision drives the links, so a client never repeats the policy.
- PostgreSQL row level security keeps one organization's rows from another's even if a query forgets to filter.

## Related topics

- [Resources, links, and problems](resources-links-and-problems.mdx)
- [ADR-0011: Armature's own OIDC issuer](https://github.com/jayhamilton/armature/blob/main/docs/adr/0011-own-oidc-issuer.md)
- [Security documentation](https://github.com/jayhamilton/armature/blob/main/docs/security/README.md)
