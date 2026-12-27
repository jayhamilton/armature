---
title: REST conventions
description: The rules every REST operation follows, signing in, queries, changes, links, and problems.
topic: reference
---

# REST conventions

These hold for every operation in the [API reference](reference/index.md). The machine readable contract is the
OpenAPI 3.1 description [`contracts/openapi/armature.openapi.yaml`](https://github.com/jayhamilton/armature/blob/main/contracts/openapi/armature.openapi.yaml),
generated from the code; a running backend serves the same at `/openapi` and `/openapi.yaml`, and Swagger UI at
`/swagger-ui.html`. Generate a client from it with any OpenAPI 3.1 generator; operation ids (`listBoard`,
`patchBoardRow`) are stable.

## Signing in

| Way | Scheme in the description | Use it from |
| --- | --- | --- |
| `Authorization: Bearer <token>` from Armature's issuer | `bearer`, `armature` (OpenID Connect discovery at `/.well-known/openid-configuration`) | Scripts (the device flow), MCP clients, peer agents |
| The session cookie after `/oauth2/authorization/armature` | `session` | A web host; a change also sends the `XSRF-TOKEN` cookie's value as `X-XSRF-TOKEN` |

An operation marked open needs no sign in. A signed in operation without credentials answers `401` with
`WWW-Authenticate` and the problem `authentication-required`.

## Paths

Resources sit at the root as camelCase singular nouns: `/board`, `/board/{boardId}/row`, `/gadgetInstance`. No path
has a version; a change that would need one is made additive instead (ADR-0020).

## Reading

| Parameter | Does |
| --- | --- |
| `fields=title,state` | Returns only these attributes (and always `id`, `href`, `@type`) |
| `state=PUBLISHED`, `state=DRAFT,PUBLISHED` | Filters: equals, or any of |
| `lastUpdate.gt=2026-12-01` | Compares: `.gt`, `.gte`, `.lt`, `.lte`, `.ne`; a dotted name is a path (`board.id=`) |
| `sort=-lastUpdate,title` | Sorts; `-` descending |
| `offset=20&limit=20` | Pages; `limit` at most 100, 20 by default |

A list answers `200`, or `206` when more match than it returns, with `X-Total-Count` and `X-Result-Count`.

## Changing

- **Create:** `POST` the collection; `201` with `Location`. Some resources let the client choose the id, and a
  repeated create answers `200`.
- **Change:** `PATCH` with `Content-Type: application/merge-patch+json` (RFC 7396) or
  `application/json-patch+json` (RFC 6902), and `If-Match` with the `ETag` your read returned. A stale version
  answers `412`; a missing `If-Match` where it is required answers `428`.
- **Lifecycle actions:** `POST` to the action's link, with no body and `If-Match`: `/board/{id}/publish`.
- **Delete:** `DELETE`; `204`.

## Links

Representations carry plain HAL `_links`. A link is present only when the resource's state and the caller's
permissions allow the action, so follow links instead of building addresses. Each `arm:` relation has a page in
the user guide under Link relations, with its method and body.

## Problems

Every error is `application/problem+json` (RFC 9457) with `type`, `title`, `status`, `detail`, a stable `code`,
any field `errors` with JSON Pointers, and `_links.help`. The `type` URI is that problem's page in the user guide
(under Problems), which says what happened, why, and what to do.

## The other surfaces

| Surface | Where | Describes it |
| --- | --- | --- |
| Server Sent Events | `GET /eventStream?board={id}` | [Event stream](https://github.com/jayhamilton/armature/blob/main/docs/api/event-stream.md) |
| Webhooks out | `/hub` subscriptions, CloudEvents signed the Standard Webhooks way | [Hub](https://github.com/jayhamilton/armature/blob/main/docs/api/hub.md), [AsyncAPI](https://github.com/jayhamilton/armature/blob/main/contracts/asyncapi/armature.asyncapi.yaml) |
| MCP | `/sse`, with messages to `/mcp/message` (the SSE transport) | [ADR-0029](https://github.com/jayhamilton/armature/blob/main/docs/adr/0029-hateoas-mcp-tools.md), [connecting Copilot](../extend/copilot-and-codex.md) |
| A2A | `/a2a`, card at `/.well-known/agent-card.json` | [ADR-0031](https://github.com/jayhamilton/armature/blob/main/docs/adr/0031-a2a-peers-act-for-a-person.md) |
| AG-UI | `POST /api/agent/chat` | [backend README](https://github.com/jayhamilton/armature/blob/main/backend/README.md) |
