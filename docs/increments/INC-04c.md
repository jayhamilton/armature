# INC-04c: The event stream

Spec: [`.work/specs/SPEC-INC-04.md`](../../.work/specs/SPEC-INC-04.md), the INC-04c section, with
decision 8 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch:
`inc/04c-event-stream`, from 04b (PR #34).

## 1. Goal and vision link

Let an open board follow its data without the browser polling: when a source changes, the board's
clients are told which gadget to read again. Serves **consolidation** (a live board, not a snapshot of
four portals) and **deliver anywhere** (one stream per client, thin events with links, the same read
path for every host).

## 2. What was built

| Piece | Contents |
| --- | --- |
| Resource | `GET /eventStream?board={id}` (new `stream` module, signed in, board read access): `gadget.data.changed` and `board.lifecycle`, each with an `id` and links; a keep-alive comment every 15 s; 30 minute streams |
| Replay | `EventLog`: the server's last 1,000 events; `Last-Event-ID` (or `?lastEventId=`) replays the board's later ones; too old or unknown gives `reset` |
| Coalescing | `Coalescer`: one `gadget.data.changed` per gadget per second, latest wins |
| Update modes | `GadgetWatch` (data source module) watches a board while a stream is open on it, reading it as the person watching. `push`: an `ExternalDataChanged` its strategy `covers` (new default method on `DataSourceStrategy`; `RestSource` covers changes under the address it reads). `poll`: read every `pollSeconds` on virtual threads, reported when the value changed |
| Lifecycle | Board transitions reach the stream after their transaction commits |
| Docs | `docs/api/event-stream.md`; an amendment to ADR-0009 on where replay comes from |

## 3. Diagrams changed

`module-stream` (new), `components`.

## 4. Decisions

- **8:** replay from an in memory log rather than the event publication registry; ADR-0009 amended.
- `covers` is a default method on the strategy port (answers `false`), so the watch never names a
  strategy and `DataSourceOpenClosedTest` still holds.
- Each connection sends on its own virtual thread, so a slow client never holds up the log or the
  others.
- The stream hears board transitions after commit (`@TransactionalEventListener`), so on PostgreSQL the
  event publication registry now records a publication for it too; `BoardEventPublicationTest` checks
  its own listener's publications only.

## 5. Evidence

- `EventStreamTest` (3, real connections): moving the demo scenario to `outage` gives exactly one
  `gadget.data.changed` for each of the three changed gadgets on Alice's board, with its data link; a
  reconnect with the first id replays the other two with the same ids; an id the server never gave
  gives `reset`; a polled REST source whose answer changes is reported; another organization's user
  gets `resource-not-found` and nobody signed in gets 401.
- `EventLogTest` (3) and `CoalescerTest` (2).
- The full backend suite passes locally on Linux; `check-svg.sh` up to date.
- GitHub checks: on the pull request.

## 6. Not done and why

- **The web hosts following the stream:** 04d (core's stream client) and 04e.
- **Board content changes** (a gadget added on another device) are not on the stream yet: boards follow
  you through local first sync (INC-01d). Adding `board.changed` is a small step once a host wants it.
- **Several servers:** each keeps its own replay log; Kafka (deferred) would share it.

## 7. Next increment's entry criteria

04d (gadget elements and core clients) starts from this merge with every check green.
