# Sequence diagrams

Sequences show one user visible scenario end to end (for example ask, answer, pin, return), so a reader can see how a question becomes a pinned, live gadget without reading the code.

PlantUML `.puml` with a rendered `.svg` next to it; participant names match class or service names ([ADR-0013](../../adr/0013-diagrams-as-code.md)). 

| Sequence | Shows | Since |
| --- | --- | --- |
| [Assistant chat](assistant-chat.svg) ([source](assistant-chat.puml)) | One message streamed from `/api/agent/chat`, a ui part resolved by the core registry, and the host's `AgentActions` changing the board | INC-00e |
| [Board resources](board-resources.svg) ([source](board-resources.puml)) | A board created and a gadget placed through the TMF 630 resources, then a stale JSON Patch refused as an RFC 9457 problem whose help link resolves | INC-01a |
| [Board version conflict](board-version-conflict.svg) ([source](board-version-conflict.puml)) | Two clients change the same board from version 4; the second is refused with `412 board-version-conflict`, follows `_links.current`, and reapplies its change | INC-01b |
| [Sign in from a browser](sign-in-bff.svg) ([source](sign-in-bff.puml)) | The backend for frontend sign in: authorization code with PKCE against Armature's own issuer, ending in an HttpOnly session cookie the board API accepts; the device flow for scripts in a note | INC-01c |
| [Share a board](share-a-board.svg) ([source](share-a-board.puml)) | Alice finds Bob with `/user`, shares her board with him as a Viewer through `/roleAssignment`, Bob reads it and is refused a change, and unsharing hides it again | INC-01c3 |
| [Board sync](board-sync.svg) ([source](board-sync.puml)) | A board made offline is sent when the network returns and pulled by another device; a stale change comes back as `board-version-conflict` and is reapplied on the current version | INC-01d1 |
| [A web host signs in and syncs](host-sign-in-and-sync.svg) ([source](host-sign-in-and-sync.puml)) | The React host finds the backend through its dev server's proxy, signs in through the backend for frontend, gets the CSRF cookie, and sends a change in the background while the indicator shows its state | INC-01d3 |
| [Lock a board](lock-a-board.svg) ([source](lock-a-board.puml)) | An owner follows `arm:lock` from a published board's links, the service publishes `BoardLocked` (INC-02b), a later change is refused as `board-read-only` with links to unlock or read the board, and unlocking makes it editable again | INC-02a |
| [Compose a board](compose-a-board.svg) ([source](compose-a-board.puml)) | The assistant proposes a whole board through `compose_board`; the panel loads the composition, shows its changes and the actions its links offer; Apply writes the board in one transaction, Undo is a new change, and a stale proposal is refused as `composition-out-of-date` | INC-03 |
| [Ask, answer, pin, return](ask-answer-pin.svg) ([source](ask-answer-pin.puml)) | The assistant answers a question from a data view; Pin puts the answer's gadget on the board through `arm:pin`; a pushed change refreshes the pinned answer on the server, and the gadget on the board reads its new value | INC-05 |
| [Explain an error](explain-an-error.svg) ([source](explain-an-error.puml)) | *Ask the assistant* on a problem: core turns it into a question, the panel sends it with the session, and the assistant reads the problem's help page with `search_help` before it answers | INC-03 |
| [Gadget data fetch](gadget-data-fetch.svg) ([source](gadget-data-fetch.puml)) | A gadget's element gets its data through `arm:data`: the server picks the strategy by `@type`, reads the demo service through `RestSource`, and shapes the answer; a pushed change reaches the open board as `gadget.data.changed` and the host reads the data again | INC-04 |
| [Capability activation](capability-activation.svg) ([source](capability-activation.puml)) | Erin registers the Fiber manifest; Alice adds its gadget type from the library, the first read activates Fiber, its data links to *Open a repair ticket*, and running it opens a ticket; disabling Fiber takes its contributions away | INC-06 |

The React host uses *board sync* from INC-01d3; the Angular host joins in INC-01d4.
| [MCP App gadget](mcp-app-gadget-render.svg) ([source](mcp-app-gadget-render.puml)) | A gadget drawn by a capability's MCP App: the app read through `arm:app`, shown in a sandboxed frame, sent the gadget data as its tool result, and a tool call refused for a limited app or passed to the server for a trusted one | INC-07d |
| [A2A board request](a2a-board-request.svg) ([source](a2a-board-request.puml)) | A peer agent reads the agent card, gets a token with client credentials, exchanges Bob's token for one that names both, and asks for a billing board; Armature carries it out as Bob capped by the peer's scopes and answers with a task whose artifacts the peer can use | INC-08b |
