# SPEC-INC-05: Ask, answer, pin, return

Status: **decided on 2026-12-22 under [ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md).**
The decisions below were taken as recommended. Started from `bb34334` (INC-04 complete, PR #37).

The plan's INC-05: "Every agent answer that carries a gadget spec gets a `pin` link; `PinnedAnswer`
resource bound to its data source and query, lifecycle `FRESH`, `STALE`, `REFRESHING`, `FAILED`; finish
the `present_chart` dashboard path."

Expected outcome (plan): "Ask a question, pin the answer, change the mock data, and the pinned gadget
shows the new value." Documentation: sequence *ask, answer, pin, return* (the plan's example, now real);
state SVG for pinned answer.

## Goal and vision outcome

**Return to information** (plan, vision outcome 3): "Answers can be pinned, and a pinned answer is a
live gadget bound to its query, not a screenshot." Today the assistant can propose whole boards, and
gadgets read live data, but an answer to a question disappears with the chat. After INC-05 an answer
that shows data is a resource with a `pin` link; pinning it puts a gadget bound to the answer's data
source on a board, and a `PinnedAnswer` keeps that answer current on the server, so the person who
comes back next week sees today's value, and later increments (INC-09 digests and notifications,
INC-08 A2A artifacts) have a current answer to send.

## Split (Decision 1)

| Part | Scope | Demo |
| --- | --- | --- |
| **05a** | Data views and answers: `DataView` (a named, described data source and query) and `DataViewCatalog` in `datasource`; the demo module contributes one view per demo service, and the *Customer services* board is built from them; the `answer` module with the `Answer` resource (`GET /answer`, `GET /answer/{id}`), kept in memory or PostgreSQL; the assistant's fourth tool, `answer_with_gadget`, which reads a view once, makes an answer, and adds an `answer` part to the chat | API test: the tool makes an answer whose value is the view's shaped data; the answer is read back by its author only |
| 05b | Pinned answers: `POST /answer/{id}/pin` (`arm:pin`), the `PinnedAnswer` resource (`/pinnedAnswer`, `arm:refresh`), its lifecycle behind `LifecycleEngine` (State pattern), refresh on a pushed change, on age, and on request; domain events `AnswerPinned`, `PinnedAnswerRefreshed`, `PinnedAnswerRefreshFailed` with schemas; problem `answer-already-pinned`; help pages; the state SVG | API test: pin an answer, move the demo scenario, and the pinned answer is `FRESH` with the new value and its board's stream says the gadget changed |
| 05c | Web: core's answer client and `answer` part resolver; an answer card in both hosts that draws the answer's gadget with the shared element and offers Pin from the link; conformance scenario *ask, answer, pin, return* | Conformance in both hosts: the assistant answers with a gadget, Pin puts it on the board, a data change shows on the pinned gadget |
| 05d | `present_chart` dashboard path: choosing *dashboard gadget* in the elicitation pins the chart as an answer, and the app shows where it went; sequence *ask, answer, pin, return*; the plan's example updated; INC-05 report and summary | MCP test: `present_chart` with a dashboard answer pins a chart and returns the pinned answer's link |

Each part is one branch and pull request (`inc/05a-answers` and so on), merged on green checks.

## Scope of INC-05a

1. **Data views** (decision 2). `DataView(id, title, description, gadgetType, values, dataSource)`: a
   named query over a data source, with the gadget type that shows it best. `DataViewCatalog` (in
   `datasource`) collects every `DataView` from `DataViewContribution` beans, refuses two with one id at
   startup, and lists them for the assistant. The data source is a JSON object exactly as a gadget
   stores it (`properties.dataSource`, SPEC-INC-04 decision 2), so a view needs no new shape.
2. **Demo views.** The demo module contributes four: `fiber-connection` (statistic), `5g-usage` (line
   chart), `devices` (table), `billing-charges` (bar chart). `DemoSetup` builds the *Customer services*
   board from the same four views, so the board and the assistant read the same queries.
3. **The `answer` module** (decision 3): allowed dependencies `board`, `datasource`, `identity`,
   `problem`, `tmf`, `patterns`, `lifecycle`. `Answer(id, organizationId, authorId, question, gadget,
   value, answeredAt)`, where `gadget` is `{ type, title, properties }` with `properties.dataSource`, and
   `value` is the shaped data when the question was answered. `AnswerService.answer(actor, question,
   view, title, type)` reads the view's source through `GadgetDataService.value` and saves the answer.
4. **Storage:** `AnswerRepository` port; in memory adapter (default) and Spring Data JDBC adapter on
   the `postgres` profile; Flyway `V7__answer.sql`. A shared contract test for both adapters.
5. **The resource.** `GET /answer` (the actor's own, newest first, TMF 630 query rules) and
   `GET /answer/{id}`: `{ id, href, @type: "Answer", question, gadget, value, answeredAt, _links: { self } }`.
   Only the author reads an answer; anyone else gets `resource-not-found` (as compositions, SPEC-INC-03
   decision 6).
6. **The tool** (decision 4). `answer_with_gadget(question, view, title?, type?)`: reads the view, makes
   the answer, records an `answer` ui part (`componentType: "answer"`, payload `{ href, id }`), and
   returns the shaped value to the model with an instruction to answer from it in one or two sentences.
   An unknown view returns the catalog; nobody signed in returns the sign in message. The system prompt
   lists the views like it lists gadget types.
7. **Docs:** link relation catalog unchanged (no new relation yet); `docs/api/tmf630-conformance.md`
   gets `/answer`; `docs/agent/tools.md` (or the agent page that lists tools) gets the fourth tool;
   module diagrams regenerated.

Out of scope for 05a: pinning, refresh, any UI.

## Scope of INC-05b

1. **Pinning.** `POST /answer/{id}/pin`, optional body `{ "board": { "id": "..." } }`. Adds a one column
   row at the bottom of the board with one gadget made from the answer's gadget, then a `PinnedAnswer`
   for it, in one transaction. Needs `answer:pin` on the board (Editors and owners have it,
   `docs/security/permissions.md`) and an editable board (`board-read-only` otherwise). Without a
   board: the board the actor last pinned to, if it still exists and may be changed, else a new board
   *Pinned answers* owned by the actor (decision 6). Answers `201` with the pinned answer and its
   `Location`. An answer is pinned once: a second pin is `answer-already-pinned` (409) with the pinned
   answer as its remedy. The answer offers `arm:pin` while it is not pinned, and `arm:pinnedAnswer`
   after.
2. **`PinnedAnswer`:** `id, organizationId, ownerId, answerId, question, boardId, gadgetId, state,
   value, refreshedAt, failure, version, creationDate, lastUpdate`. `failure` is the problem of the last
   failed refresh (type, title, detail). Storage as answers: port, in memory and JDBC adapters,
   `V8__pinned_answer.sql`.
3. **Lifecycle** (decision 7). `PinnedAnswerState` (sealed, State pattern) and
   `PinnedAnswerLifecycle implements LifecycleEngine`: `FRESH` (initial), `STALE`, `REFRESHING`,
   `FAILED`; events `MARK_STALE` (FRESH to STALE), `REFRESH` (FRESH, STALE, or FAILED to REFRESHING),
   `SUCCEED` (REFRESHING to FRESH), `FAIL` (REFRESHING to FAILED). A test checks states and events agree,
   and writes the state diagram (`-Dlifecycle.write=true`), as the composition lifecycle does.
4. **Refresh** (decision 8), run as the pinned answer's owner, through the gadget's own data source
   (`GadgetDataService.read`), so a refresh sees exactly what the gadget shows and is refused exactly
   when the owner may no longer read the board:
   - **pushed change:** an `ExternalDataChanged` that the gadget's source covers marks the answer
     stale and refreshes it at once;
   - **age:** a scheduler (`armature.answer.refresh-tick`, default 60 s) refreshes answers older than
     `armature.answer.refresh-after` (default 1 hour), and fails a refresh stuck for more than 2 minutes;
   - **on request:** `POST /pinnedAnswer/{id}/refresh` (`arm:refresh`).
   A successful refresh stores the value and time; when the value changed it also publishes
   `GadgetDataChanged`, so open boards redraw the gadget (SPEC-INC-04, 04c). A pinned answer whose
   gadget or board is gone is deleted, and its answer offers `arm:pin` again.
5. **Resource.** `GET /pinnedAnswer` (own, newest first, TMF 630) and `GET /pinnedAnswer/{id}`:
   `{ id, href, @type: "PinnedAnswer", question, state, value, refreshedAt, failure?, answer, board,
   gadgetInstance, _links: { self, arm:answer, arm:board, arm:gadgetInstance, arm:refresh? } }`.
   `arm:refresh` appears when the state accepts `REFRESH`. Owner only, as answers.
6. **Events:** `AnswerPinned` (`dev.armature.answer.pinned`), `PinnedAnswerRefreshed`
   (`dev.armature.answer.refreshed`, with `changed`), `PinnedAnswerRefreshFailed`
   (`dev.armature.answer.refresh-failed`, with the problem type): schemas in `contracts/events/`,
   catalog pages in `docs/api/events/`, recorded in the JDBC publication registry like board events.
7. **Docs:** relations `pin`, `pinnedAnswer`, `refresh`, `answer` in `docs/api/link-relations.md` with
   help pages; problem page `answer-already-pinned`; state SVG
   `docs/architecture/state/pinned-answer`; `.http` walkthrough.

## Scope of INC-05c

1. **Core:** `AnswerResource`, `PinnedAnswerResource`, `AnswerClient` (`load`, `pin` following
   `arm:pin`, `loadPinned`, `refresh` following `arm:refresh`), the `answer` part resolver
   (`answerHref`), `HostSync.answers()`. Fake board server learns answers and pinning for tests and
   conformance.
2. **Hosts:** `AnswerCard` (React) and `answer-card` (Angular): the question, the answer's gadget drawn
   with the shared element (`@armature/elements`) from the answer's stored value, and a Pin button
   while `arm:pin` is offered, pinning to the board on screen when it is a server board. After
   pinning: "Pinned to *board*" with the pinned answer's state, and the host syncs so the gadget
   appears. Same labels in both hosts.
3. **Conformance:** *ask, answer, pin, return* in both hosts: the stubbed assistant answers with an
   answer part, Pin adds the gadget to the board, a change to the data shows on the pinned gadget.

## Scope of INC-05d

1. **`present_chart`:** when the elicitation answers *dashboard gadget* and the MCP request has a
   signed in actor (INC-03c), the chart becomes an answer (a `StaticJsonSource` with the chart's rows)
   and is pinned with the default board rule; the structured content gains `pinnedAnswer` (`href`,
   board title) and the app says "Pinned to *board*". Without an actor, or if pinning is refused, it
   renders in the conversation and says why. `mcpapp` may then depend on `answer`.
2. **Docs:** sequence `ask-answer-pin` (PlantUML, from the real classes), the plan's example sequence
   updated to point at it, container and component views if the new module changes them, INC-05d report
   with the INC-05 summary.

## Decisions taken

1. **Four parts**, each aimed at under about 1,500 changed lines (guardrail 6), in the order backend
   answers, backend pins, web, MCP App and summary, so each merge leaves everything working.
2. **The assistant answers from named data views, not from raw endpoints.** A view is a data source
   plus `select` and `map`, named and described, with the gadget type that suits it. A small local model
   (Ollama, the default) cannot be relied on to write JSON Pointers into TMF payloads it has not seen;
   choosing a view by name is the same kind of choice as choosing a gadget type. Views are the seed of
   the data sources capabilities contribute in INC-06, where they move into manifests.
3. **A new `answer` module,** not part of `agent` or `board`: answers and pinned answers outlive the chat
   that made them and will be made by other callers (`present_chart` here, the A2A agent in INC-08), and
   they depend on boards and data sources, which must not depend on them.
4. **One more tool, four in all.** INC-03 brought the tools down from seven to three; answering with data
   needs a tool that reads data and makes a resource, which neither `navigate_boards` nor
   `compose_board` should do. The plan names the same capability as the A2A skill `answer-with-gadget`
   (INC-08). The tool selection measurement is not run in this increment (the owner asked on 2026-12-21
   not to have tasks that need a local model run for now); the report says so.
5. **An answer is a stored resource with its own `pin` link,** rather than a gadget spec in the chat that
   the client posts back. The pin link then names exactly one answer, the server pins what it answered
   (not what a client sends), and an answer can be read later by the A2A agent.
6. **Default board for a pin:** the board last pinned to, else a new *Pinned answers* board. The chat
   panel always sends the board on screen when it has one, so the default is mainly for `present_chart`
   from an outside MCP host, where there is no board on screen.
7. **The pinned answer's lifecycle has the plan's four states and nothing more.** A pinned answer whose
   gadget is removed is deleted rather than given a fifth state: removing the gadget is how a person
   unpins, and nothing remains to keep current.
8. **Refresh through the gadget,** not through a copy of the source on the pinned answer. The gadget is
   what the person sees; if they change its source, the pinned answer follows. The answer keeps the
   source as it was answered, for the record.
9. **The pinned gadget reads its own data as every gadget does** (`arm:data`, SPEC-INC-04). The pinned
   answer's stored value is for what reads answers without a browser (digests, notifications, peer
   agents); hosts do not read it to draw the gadget.
10. **05b stays one part at about 2,400 changed lines** (amended while building it), over guideline 6's
    1,500. About 1,000 of them are tests, event schemas, and help and catalog pages; the code is about
    1,300. Splitting would ship either a pinned answer that nothing keeps current, or a refresher with
    nothing to refresh, and neither can be demonstrated alone. The report says so.
