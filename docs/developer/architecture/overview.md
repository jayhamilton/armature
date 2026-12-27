---
title: Architecture overview
description: The containers Armature is made of, what each owns, and how one request flows through them.
topic: concept
---

# Architecture overview

[![Armature at a glance: people, agents, and other systems reach the server, which holds boards, the assistant, data sources, and capabilities](../../architecture/c4/overview.svg)](../../architecture/c4/overview.svg)

People work in a web app; AI apps, peer agents, and other systems reach the same server through its other doors.
Every one of them acts as a signed in person, under the same rules. The dashed boxes, OpenAI Codex and the OpenAI and
Copilot models, are options that are not built yet: see [Use Copilot and Codex](../extend/copilot-and-codex.md).

## The containers

The same picture in detail, with what each part runs on. Select a picture to open it at full size.

[![Armature's containers](../../architecture/c4/container-current.svg)](../../architecture/c4/container-current.svg)

| Container | Where | Owns |
| --- | --- | --- |
| `armature-ms` | [`backend/`](https://github.com/jayhamilton/armature/blob/main/backend) | Every resource, its rules and lifecycle, identity, the assistant, capabilities, events, channels. Spring Boot 4 with Spring Modulith, one deployable |
| `@armature/core` | [`web/packages/core`](https://github.com/jayhamilton/armature/blob/main/web/packages/core) | Framework free TypeScript every host shares: the local board store, sync, problems, links, capabilities, the assistant's cards |
| `@armature/elements` | [`web/packages/elements`](https://github.com/jayhamilton/armature/blob/main/web/packages/elements) | The gadgets, as Lit custom elements that draw from `config` and `data` alone |
| Hosts | [`web/hosts/react`](https://github.com/jayhamilton/armature/blob/main/web/hosts/react), [`web/hosts/angular`](https://github.com/jayhamilton/armature/blob/main/web/hosts/angular) | The app shell around core and elements. React is the reference; Angular must match it |
| Contracts | [`contracts/`](https://github.com/jayhamilton/armature/blob/main/contracts) | What every stack reads: the OpenAPI and AsyncAPI descriptions, event schemas, the capability manifest schema |
| Capabilities | [`capabilities/`](https://github.com/jayhamilton/armature/blob/main/capabilities) | Demo manifests and their help: Fiber, 5G, Device Management, Billing, an MCP server, an A2A agent |
| PostgreSQL | `postgres` profile | Boards, identity, the event publication registry, the audit trail, with row level security per organization. An in memory store serves demos |

## One request, end to end

Alice changes a board's title in the React host:

1. The host asks core to change the board. Core changes the copy in IndexedDB at once and queues the change.
2. Core sends `PATCH /board/{id}` with the version it changed in `If-Match`, using her session (or a bearer token).
3. In the backend, `BoardController` turns HTTP into a `BoardService` call. `AccessPolicy` checks `board:edit`,
   the board's lifecycle checks that it may change, and the version must match.
4. The change is saved with its domain event in one transaction; the answer carries the new `ETag` and the links
   Alice may follow now.
5. Listeners in other modules react to the event after commit: the event stream tells other open browsers, the hub
   tells webhook subscribers, the audit trail records it.

If any check fails, the answer is an RFC 9457 problem whose `type` is a page of the user guide.

## The other doors

The same domain serves three more surfaces, each acting as the signed in person:

- **MCP** at `/sse`: the assistant's tools and the help pages, for MCP clients such as Claude Desktop and
  [GitHub Copilot](../extend/copilot-and-codex.md).
- **A2A** at `/a2a`, with its card at `/.well-known/agent-card.json`: goal level skills for peer agents.
- **AG-UI** at `/api/agent/chat`: the assistant's chat, streamed to the hosts.

## Related topics

- [Backend modules](backend-modules.md)
- [Web hosts and sync](web-hosts-and-sync.md)
- [The C4 views](https://github.com/jayhamilton/armature/blob/main/docs/architecture/c4/README.md)
