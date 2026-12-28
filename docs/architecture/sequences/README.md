# Sequence diagrams

Sequences show one user visible scenario end to end (for example ask, answer, pin, return), so a reader can see how a question becomes a pinned, live gadget without reading the code.

PlantUML `.puml` with a rendered `.svg` next to it; participant names match class or service names ([ADR-0013](../../adr/0013-diagrams-as-code.md)).

Select a picture to open it at full size.

- [Assistant chat](#assistant-chat)
- [Board resources](#board-resources)
- [Board version conflict](#board-version-conflict)
- [Sign in from a browser](#sign-in-from-a-browser)
- [Share a board](#share-a-board)
- [Board sync](#board-sync)
- [A web host signs in and syncs](#a-web-host-signs-in-and-syncs)
- [Lock a board](#lock-a-board)
- [Compose a board](#compose-a-board)
- [Ask, answer, pin, return](#ask-answer-pin-return)
- [Explain an error](#explain-an-error)
- [Gadget data fetch](#gadget-data-fetch)
- [Capability activation](#capability-activation)
- [MCP App gadget](#mcp-app-gadget)
- [A2A board request](#a2a-board-request)
- [Event to notification](#event-to-notification)

## Assistant chat

One message streamed from `/api/agent/chat`, a ui part resolved by the core registry, and the host's `AgentActions` changing the board.

[![Assistant chat](assistant-chat.svg)](assistant-chat.svg)

Since INC-00e. Source: [`assistant-chat.puml`](assistant-chat.puml).

## Board resources

A board created and a gadget placed through the TMF 630 resources, then a stale JSON Patch refused as an RFC 9457 problem whose help link resolves.

[![Board resources](board-resources.svg)](board-resources.svg)

Since INC-01a. Source: [`board-resources.puml`](board-resources.puml).

## Board version conflict

Two clients change the same board from version 4; the second is refused with `412 board-version-conflict`, follows `_links.current`, and reapplies its change.

[![Board version conflict](board-version-conflict.svg)](board-version-conflict.svg)

Since INC-01b. Source: [`board-version-conflict.puml`](board-version-conflict.puml).

## Sign in from a browser

The backend for frontend sign in: authorization code with PKCE against Armature's own issuer, ending in an HttpOnly session cookie the board API accepts; the device flow for scripts in a note.

[![Sign in from a browser](sign-in-bff.svg)](sign-in-bff.svg)

Since INC-01c. Source: [`sign-in-bff.puml`](sign-in-bff.puml).

## Share a board

Alice finds Bob with `/user`, shares her board with him as a Viewer through `/roleAssignment`, Bob reads it and is refused a change, and unsharing hides it again.

[![Share a board](share-a-board.svg)](share-a-board.svg)

Since INC-01c3. Source: [`share-a-board.puml`](share-a-board.puml).

## Board sync

A board made offline is sent when the network returns and pulled by another device; a stale change comes back as `board-version-conflict` and is reapplied on the current version.

[![Board sync](board-sync.svg)](board-sync.svg)

Since INC-01d1. Source: [`board-sync.puml`](board-sync.puml).

## A web host signs in and syncs

The React host finds the backend through its dev server's proxy, signs in through the backend for frontend, gets the CSRF cookie, and sends a change in the background while the indicator shows its state.

[![A web host signs in and syncs](host-sign-in-and-sync.svg)](host-sign-in-and-sync.svg)

Since INC-01d3. Source: [`host-sign-in-and-sync.puml`](host-sign-in-and-sync.puml).

## Lock a board

An owner follows `arm:lock` from a published board's links, the service publishes `BoardLocked` (INC-02b), a later change is refused as `board-read-only` with links to unlock or read the board, and unlocking makes it editable again.

[![Lock a board](lock-a-board.svg)](lock-a-board.svg)

Since INC-02a. Source: [`lock-a-board.puml`](lock-a-board.puml).

## Compose a board

The assistant proposes a whole board through `compose_board`; the panel loads the composition, shows its changes and the actions its links offer; Apply writes the board in one transaction, Undo is a new change, and a stale proposal is refused as `composition-out-of-date`.

[![Compose a board](compose-a-board.svg)](compose-a-board.svg)

Since INC-03. Source: [`compose-a-board.puml`](compose-a-board.puml).

## Ask, answer, pin, return

The assistant answers a question from a data view; Pin puts the answer's gadget on the board through `arm:pin`; a pushed change refreshes the pinned answer on the server, and the gadget on the board reads its new value.

[![Ask, answer, pin, return](ask-answer-pin.svg)](ask-answer-pin.svg)

Since INC-05. Source: [`ask-answer-pin.puml`](ask-answer-pin.puml).

## Explain an error

*Ask the assistant* on a problem: core turns it into a question, the panel sends it with the session, and the assistant reads the problem's help page with `search_help` before it answers.

[![Explain an error](explain-an-error.svg)](explain-an-error.svg)

Since INC-03. Source: [`explain-an-error.puml`](explain-an-error.puml).

## Gadget data fetch

A gadget's element gets its data through `arm:data`: the server picks the strategy by `@type`, reads the demo service through `RestSource`, and shapes the answer; a pushed change reaches the open board as `gadget.data.changed` and the host reads the data again.

[![Gadget data fetch](gadget-data-fetch.svg)](gadget-data-fetch.svg)

Since INC-04. Source: [`gadget-data-fetch.puml`](gadget-data-fetch.puml).

## Capability activation

Erin registers the Hosting manifest; Alice adds its gadget type from the library, the first read activates Hosting, its data links to *Open a support ticket*, and running it opens a ticket; disabling Hosting takes its contributions away.

[![Capability activation](capability-activation.svg)](capability-activation.svg)

Since INC-06. Source: [`capability-activation.puml`](capability-activation.puml).

## MCP App gadget

A gadget drawn by a capability's MCP App: the app read through `arm:app`, shown in a sandboxed frame, sent the gadget data as its tool result, and a tool call refused for a limited app or passed to the server for a trusted one.

[![MCP App gadget](mcp-app-gadget-render.svg)](mcp-app-gadget-render.svg)

Since INC-07d. Source: [`mcp-app-gadget-render.puml`](mcp-app-gadget-render.puml).

## A2A board request

A peer agent reads the agent card, gets a token with client credentials, exchanges Bob's token for one that names both, and asks for a billing board; Armature carries it out as Bob capped by the peer's scopes and answers with a task whose artifacts the peer can use.

[![A2A board request](a2a-board-request.svg)](a2a-board-request.svg)

Since INC-08b. Source: [`a2a-board-request.puml`](a2a-board-request.puml).

## Event to notification

The Hosting service's hub sends a signed `site.slowed`; Armature checks it, refreshes Alice's pinned answer as Alice, and tells her on Teams with a link to the board; hub subscribers hear of the refresh as a CloudEvent.

[![Event to notification](event-to-notification.svg)](event-to-notification.svg)

Since INC-09. Source: [`event-to-notification.puml`](event-to-notification.puml).
