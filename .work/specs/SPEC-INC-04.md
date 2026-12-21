# SPEC-INC-04: Data source strategies

Status: **decided on 2026-12-21 under [ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md).**
The decisions below were taken as recommended. Started from `6f4b5cb` (INC-03 complete, PR #32).

The plan's INC-04: "Finish SPEC-73 as `DataSourceStrategy` (`StaticJsonSource`, `RestSource`); the four
demo services (Fiber, 5G, Device Management, Billing) as mock services with TMF shaped APIs; data source
updateMode (push, poll, none) and the per client SSE event stream with Last-Event-ID replay and per
gadget coalescing; built in gadgets rebuilt as custom elements in @armature/elements (charts on
Chart.js), rendered unchanged by the React and Angular hosts."

Expected outcome (plan): "Gadgets bind to live mock data; adding `RestSource` required no edit to
`StaticJsonSource` or the gadget host." Documentation: component C4 for data sources; sequence *gadget
data fetch*. Skill introduced: `armature-add-data-source`.

## Goal and vision outcome

**Consolidation** (plan, vision): one board shows what four portals show today. A gadget no longer
carries its numbers; it names a data source, and the server fetches, shapes, and refreshes the data. A
new kind of source (MCP tool in INC-07, A2A skill in INC-08) is a new strategy class registered by
`@type`, with no change to the gadgets, the hosts, or the other strategies. **Deliver anywhere:** every
host renders the same gadget elements, so a gadget is written once.

## Split (Decision 1)

| Part | Scope | Demo |
| --- | --- | --- |
| **04a** | Backend: `DataSourceStrategy` port, `DataSourceRegistry`, `StaticJsonSource`, `RestSource` (endpoints from SPEC-73, address allow list, credentials applied server side); shaping (`select`, `map`); `GET /gadgetInstance/{id}/data` and the `data` link; problems `data-source-invalid` and `data-source-unavailable`; the Open/Closed architecture test; skill `armature-add-data-source` | API test: a gadget bound to a static source and one bound to a REST source both answer through the same link |
| 04b | Demo services: the `demo` module with Fiber (TMF638, TMF642, TMF621), 5G (TMF638, TMF635), Device Management (TMF639), Billing (TMF678), one scenario (outage, failover, usage spike, overage, credit) moved by `POST /demo/scenario/{step}`; their four endpoints seeded; a *Customer services* board for the demo users | `.http` walkthrough: read the board's gadgets' data, move the scenario to `outage`, read again |
| 04c | Event stream: `GET /eventStream?board={id}` (SSE, one per client), replay by `Last-Event-ID`, per gadget coalescing, `updateMode` `push` (the demo services signal changes) and `poll` (the server polls while someone watches) | Stream test: an outage step produces one `gadget.data.changed` per bound gadget; a reconnect replays what was missed |
| 04d | Web: `@armature/elements` (Lit) with every built in gadget as a custom element, charts on Chart.js; `@armature/core` gets the gadget data client, the board event stream client, and the data source in `gadgetProperties` | Element tests (config to chart mapping); core tests (stream fan out, reconnect, reset) |
| 04e | Hosts: React and Angular render the elements inside their gadget cards and feed them data and updates; Recharts and ngx-charts removed; conformance scenario; component C4 and sequence *gadget data fetch*; INC-04 report and summary | Conformance in both hosts: a bound gadget shows the mock value and changes when the scenario moves |

Each part is one branch and pull request (`inc/04a-data-sources` and so on), merged on green checks.

## Scope of INC-04a

1. **The port.** `DataSourceStrategy` (secondary port, `datasource` module):
   `String type()` (its `@type`), and `JsonNode fetch(DataSourceSpec spec)`. `DataSourceSpec` is the
   source's JSON object as stored on the gadget, with typed accessors for the common members
   (`@type`, `updateMode`, `pollSeconds`, `select`, `map`). A strategy reads its own members.
2. **The registry.** `DataSourceRegistry` collects every `DataSourceStrategy` bean by `type()`; two with
   one type fail startup. Callers ask the registry; nothing branches on `@type` (ArchUnit rule from the
   plan, guardrail 3).
3. **`StaticJsonSource`:** `{ "@type": "StaticJsonSource", "value": <any JSON> }`. Returns `value`.
4. **`RestSource`:** `{ "@type": "RestSource", "endpoint": { "id": "..." }, "path": "/service?x=1" }`.
   Reads the endpoint from `EndpointStore` (SPEC-73), appends `path`, sends `GET` with `Accept:
   application/json`, applies the endpoint's credential (`header` or `basic`) on the server, so it
   never reaches the browser. Timeouts: 3 s connect, 10 s read.
   - **Allowed addresses** (decision 3, SPEC-73 section 4): an address starting with `/` is this
     backend's own (the demo services), resolved against the local server port; any other must be
     `http` or `https` with a host listed in `armature.datasource.allowed-hosts` (empty by default).
     Redirects are not followed.
5. **Shaping** (decision 4), applied by `GadgetDataService` after any strategy, so strategies stay small:
   `select` is a JSON Pointer into the result (for example `/0/usage`); `map` turns each element of an
   array into a new object, `{ "name": "/usageDate", "value": "/usageCharacteristic/0/value" }`.
6. **Where a gadget keeps its source** (decision 2): `properties.dataSource` on the gadget instance, a
   JSON object with `@type`. `updateMode` is `push`, `poll`, or `none` (default `none`); `pollSeconds`
   defaults to 60, minimum 5.
7. **The resource.** `GET /gadgetInstance/{id}/data` answers `{ "@type": "GadgetData", "gadgetInstance":
   { id, href }, "dataSource": { "@type", "updateMode" }, "value": <shaped JSON>, "fetchedAt", "_links":
   { self, gadgetInstance } }` with an `ETag` of the value's hash, and `304` for a matching
   `If-None-Match`. Reading needs read access to the gadget's board (the AccessPolicy, as for the gadget).
   A gadget instance shows a `data` link exactly when it has a data source.
8. **Problems:** `data-source-invalid` (422: unknown `@type`, missing endpoint, address not allowed, bad
   `select` or `map`), `data-source-unavailable` (502: the source did not answer, timed out, or answered
   with an error or something other than JSON). Each has a help page, a `@ProducesProblem` test, and
   remediation links (`gadgetInstance` to fix the configuration).
9. **Endpoints:** `EndpointStore` gains an internal read of the stored credential for `RestSource`; the
   CRUD API is unchanged.
10. **Patterns and teaching:** `DataSourceStrategy`, `DataSourceRegistry`, both strategies carry
    `@DesignPattern(STRATEGY...)` and `@SolidPrinciple(OPEN_CLOSED...)`; Javadoc in the teaching format;
    `docs/patterns/strategy-registry.md` gets the data source example. A test fails if either strategy
    refers to the other or to the registry (the plan's measurable outcome).
11. **Skill:** `.claude/skills/armature-add-data-source/SKILL.md`: the steps, files, and checks for a new
    strategy, pointing at the plan and the pattern page.

Out of scope for 04a: the demo services, the event stream, any UI.

## Scope of INC-04b

1. **The `demo` module** (Spring Modulith module, allowed to depend on `datasource`, `board`, `identity`,
   `problem`), switched by `armature.demo.enabled` (default true, like the demo users). Paths under
   `/demo`, open without sign in, because they stand in for outside systems.
2. **TMF shaped mock APIs** (decision 6: read paths only, plus the trouble ticket command), each item with
   `id`, `href`, `@type`:
   - Fiber: `/demo/fiber/service` (TMF638 `Service`, with `serviceCharacteristic` connection health),
     `/demo/fiber/alarm` (TMF642 `Alarm`, the outage), `POST /demo/fiber/troubleTicket` (TMF621).
   - 5G: `/demo/5g/service` (TMF638 failover lines), `/demo/5g/usage` (TMF635 `Usage`, one per day).
   - Device Management: `/demo/devices/resource` (TMF639 `Resource`: routers, firmware, failover state).
   - Billing: `/demo/billing/customerBill` (TMF678 `CustomerBill` with charges by service).
3. **One scenario** (`DemoScenario`): `normal`, `outage` (fiber degraded and an alarm raised, routers fail
   over, 5G usage spikes), `restored`, `billed` (the bill with an overage charge), `credited` (a credit
   posts). `POST /demo/scenario/{step}` moves it; `GET /demo/scenario` reads it. Each step publishes
   `ExternalDataChanged` (a `datasource` event: "data under this address changed") for the services it
   touched, which is how a pushing source reports a change.
4. **Seeded endpoints:** the four services' endpoints in `EndpointStore`, with relative addresses and
   tags matching gadget tags.
5. **Demo board:** *Customer services* for Alice (decision 7): connection health (statistic), data usage
   (line chart), devices (table), and charges by service (bar chart), each bound with `RestSource`,
   `updateMode` `push`.
6. `.http` walkthrough `backend/http/demo-services.http`; module docs.

## Scope of INC-04c

1. **`GET /eventStream?board={id}`** (`text/event-stream`, signed in, board read access) in a new `stream`
   module (depends on `board`, `datasource`, `identity`, `problem`).
2. **Events** (thin, with links, ADR-0009): `gadget.data.changed` `{ gadgetInstance: { id, href }, _links:
   { data } }`; `board.lifecycle` from the board module's lifecycle events `{ board: { id, href }, state }`.
   Every event has an `id`. A comment line every 15 s keeps proxies from closing the stream.
3. **Replay** (decision 8): an in memory `EventLog` keeps the last 1,000 events of the server; a request
   with `Last-Event-ID` gets every later event for its board first. When the id is older than the log, the
   stream starts with `reset`, telling the client to refetch everything.
4. **Coalescing:** at most one `gadget.data.changed` per gadget per second; changes inside the window
   collapse into one sent at its end (latest wins).
5. **Update modes:** `push`: an `ExternalDataChanged` whose address covers a watched gadget's source
   raises `gadget.data.changed`. `poll`: while at least one stream watches a board, the server fetches each
   polled gadget's data every `pollSeconds`, and raises the event when the value's hash changed. `none`:
   nothing.

## Scope of INC-04d

1. **`web/packages/elements`** (`@armature/elements`, Lit and Chart.js, both in the dependency policy):
   one custom element per built in gadget: `armature-bar-chart`, `armature-line-chart`,
   `armature-area-chart`, `armature-pie-chart`, `armature-bubble-chart`, `armature-number-card`,
   `armature-statistic`, `armature-table`, `armature-text`, `armature-video`, `armature-illustration`.
   The contract (ADR-0015): properties `config` (the gadget's property values by key) and `data` (the data
   source's value, used instead of the inline data when present); theming through the `--app-*` custom
   properties. The element is the gadget's body; the card around it (title, configure, remove) stays the
   host's (decision 9). A registry maps the hosts' `componentType` to tag names.
2. Pure functions turn `config` and `data` into Chart.js configuration, tested with `node --test`.
3. **Core:** `GadgetDataClient` (follows the `data` link with the host's session), `BoardEventStream`
   (one `EventSource` per open board, fans events out by gadget, refetches everything on `reset`),
   `gadgetProperties` also writes `dataSource` when the gadget's `dataSource` property holds one.
4. CI: an elements workflow (build and test, Linux and Windows).

## Scope of INC-04e

1. React and Angular render the elements in their gadget cards (React 19 sets properties on custom
   elements; Angular uses `CUSTOM_ELEMENTS_SCHEMA`), feed `data` from the data client, and refresh on
   stream events. Their own chart and gadget body components go.
2. Remove `recharts` (React) and `@swimlane/ngx-charts` (Angular), as the dependency policy says.
3. Conformance: *a gadget bound to a data source shows its value and follows a change* (both hosts).
4. Docs: component C4 for data sources, sequence *gadget data fetch*, `docs/api/events/` pages for the
   two stream events, INC-04 report with the summary.

## Decisions taken

1. **Five parts**, each under about 1,500 changed lines where possible, in the order backend, demo, stream,
   web packages, hosts, so each merge leaves everything working.
2. **The source lives on the gadget instance** as `properties.dataSource`, not as a separate resource:
   a data source is configuration of one gadget, and boards already sync gadget properties. A shared,
   named source is what an endpoint already is. Revisit when pinned answers (INC-05) need one source for
   many gadgets.
3. **Address allow list** instead of a general outbound proxy: relative addresses reach this backend's
   own demo services; anything else must be listed. This is the SSRF mitigation SPEC-73 asked for, at
   its simplest. Redirects are not followed, so a listed host cannot bounce a request elsewhere.
4. **Shaping is not a strategy's job.** `select` and `map` run after any strategy, so the TMF shaped demo
   data becomes chart rows without each strategy learning to shape.
5. **Fetching is on the server,** never from the browser: credentials stay on the server, one read path
   serves every host and the assistant, and the server can poll so browsers do not.
6. **Mock services are in the backend process** under `/demo`, not separate servers, so the demo runs
   with one command; they are still reached over HTTP through `RestSource`, so nothing is faked inside
   the strategy.
7. **Demo board for Alice only,** seeded once when the demo users are on, so the demo opens on live data
   without changing anyone else's boards.
8. **Replay from an in memory log,** not from the event publication registry as ADR-0009 sketched:
   gadget data notices are not domain events and are not recorded there, and completed publications are
   not kept in order per board. One node is enough until Kafka (deferred); a client too far behind gets
   `reset` and refetches, which local first sync already does well. ADR-0009 gets a note.
9. **The element is the gadget's body, the card is the host's.** Title bar, configure, and remove use
   each host's own design system and dialogs; the part every gadget type differs in is shared. A later
   increment can move the card into elements too.
10. **All eleven built in gadgets become elements,** including text, video, and illustration, so no host
    keeps a gadget body of its own. *Amended in 04d:* ten do. The text gadget renders markdown, which
    needs a sanitizer; the React host uses DOMPurify, which the dependency policy does not list, so the
    text gadget stays in each host until the policy says which sanitizer the elements may use.
