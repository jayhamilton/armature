---
title: Web hosts and sync
description: How the web hosts share core and elements, keep boards in IndexedDB, and sync with the server.
topic: concept
---

# Web hosts and sync

A host is a thin app shell. What a host does that matters is in two packages every host installs:

- **`@armature/core`**, framework free TypeScript: the board store, sync, links, problems, capabilities, and the
  assistant's cards. Behavior written here is written once for every host.
- **`@armature/elements`**, Lit custom elements, one per gadget. An element draws from two properties, `config` and
  `data`, and nothing else, so every host renders it unchanged.

The layers, with hosts that are planned but not built (Svelte, Lit, and plain HTML):

[![Web hosts over the elements and core packages](../../architecture/c4/web-layers-target.svg)](../../architecture/c4/web-layers-target.svg)

## Local first

The host works on a copy in IndexedDB. A change is applied to the copy at once and queued in an outbox; `BoardSync`
sends queued changes one at a time as `PATCH`, `POST`, or `DELETE` with `If-Match`, and applies the server's
answer. A sync state machine (XState) reports On this device, Sign in to sync, Syncing, Synced, Offline, Sync conflict,
or Sync error. A `412` is a conflict the person resolves; nothing is overwritten silently.

[![Board sync: a board made offline is sent when the network returns, and a stale change is applied again](../../architecture/sequences/board-sync.svg)](../../architecture/sequences/board-sync.svg)

The host pulls on start, focus, and reconnect. Gadget data and lifecycle changes arrive at once over one Server Sent
Events stream per board (`/eventStream?board={id}`), as thin events with links to follow.

## What a board offers

A host never decides what a person may do. Core's `boardCommands` reads the board's links and answers what the bar
beside the title shows: at most one main button, and a menu with the rest. A command that cannot be undone, such as
archiving, carries the question to ask first. Each host only draws the answer, so the two cannot drift apart.

## Hosts

React is the reference host; Angular must match it, and a shared Playwright conformance suite runs the same
scenarios against both. A new host wraps core and elements and passes that suite.

Each host installs its own copy of core and elements. After changing either package, run `npm run core:refresh` in the
host, and restart its development server (for React, with `npm run dev -- --force`); otherwise it keeps running the
old copy.

### Drawing in the Angular host

The Angular host is zoneless: it draws only what is marked as changed. A template event or a signal marks its view; an
answer from IndexedDB or a subscription does not. The event service, the board repository, and board editing therefore
ask `RedrawService` for a redraw after each change. Do not call `ApplicationRef.tick()` for this: with nothing marked
it draws nothing, and the screen catches up only at the next click or mouse move.

Every read of a board returns new objects. The board tracks its gadgets by `instanceId`, and a gadget is built again
only when its data changed. A gadget that must keep running, such as an MCP App, overrides `updateConfiguration` in
`GadgetBase` to take the change without starting over.

## Related topics

- [Architecture overview](overview.md)
- [Add a gadget element](../extend/add-a-gadget-element.md)
- [ADR-0010: local first UI](https://github.com/jayhamilton/armature/blob/main/docs/adr/0010-local-first-ui.md)
- [ADR-0027: the sync protocol](https://github.com/jayhamilton/armature/blob/main/docs/adr/0027-local-first-sync-protocol.md)
