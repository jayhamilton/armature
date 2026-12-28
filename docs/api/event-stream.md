# Event stream

`GET /eventStream?board={id}` is a board's events as Server Sent Events, one stream per client and
board ([ADR-0009](../adr/0009-sse-not-websockets.md), SPEC-INC-04, 04c). It needs a signed in person
who may read the board; anyone else gets the same `resource-not-found` the board itself would give.

Events are thin: they say what changed and carry the link to read it, so a client reads the change
through the same resources it always uses. There is one read path, whether the change came over the
stream or not.

| Event | Data | What a client does |
| --- | --- | --- |
| `gadget.data.changed` | `gadgetInstance` (`id`, `href`), `_links.data` | Reads the gadget's data again through `_links.data` (with `If-None-Match`, so an unchanged value costs a `304`) |
| `board.lifecycle` | `board` (`id`, `href`), `from`, `to`, `boardVersion`, `_links.board` | Reads the board again for its new links (publish, lock, archive) |
| `reset` | `_links.board` | It missed more than the server kept: reads the board and every gadget's data again |

A comment line (`: keep-alive`) is sent every 15 seconds, so proxies do not close a quiet stream. A
stream lasts 30 minutes; the browser's `EventSource` reconnects by itself.

## When gadgets report changes

A gadget's data source says how in `updateMode`:

- `push`: the source reports changes itself (the demo services do when their scenario moves; a webhook or
  an MCP `resources/updated` would too). Its strategy decides which changes cover it.
- `poll`: while at least one stream is open on the board, the server reads the source every
  `pollSeconds` (at least 5, 60 when not set) and reports when the value changed. Browsers never poll.
- `none`: never.

**Coalescing.** A gadget gets at most one `gadget.data.changed` a second: the first change goes at once,
and changes in the second after it collapse into one sent when the second ends.

## Missed events

Every event has an `id`, increasing across the server. A client that reconnects sends the last one it saw
as `Last-Event-ID` (the browser does this itself; a client that cannot set headers may send
`?lastEventId=`). The server replays the board's later events first, from the last 1,000 events it keeps
in memory (`armature.stream.replay-capacity`). When the id is older than that, or not one the server
gave (for example after a restart), the stream starts with `reset` instead.

Replay lives in memory, not in the event publication registry (SPEC-INC-04, decision 8), so on several
servers each keeps its own; a client that lands on another server gets `reset`, which local first sync
already handles.

Try it: `curl -N -H "Authorization: Bearer $TOKEN" "http://localhost:8080/eventStream?board=$BOARD"`, then
`curl -X POST http://localhost:8080/demo/scenario/slowdown` in another terminal.
