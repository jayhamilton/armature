# SPEC-INC-03: Agent on real state

Status: **decided on 2026-12-21 under [ADR-0025](../../docs/adr/0025-increments-proceed-without-approval.md).**
The decisions below were taken as recommended. 03a ships as two pull requests (decision 12):
`inc/03a-board-composition` (03a1) and `inc/03a2-tool-selection-harness`, both from `5372f49` (INC-02
complete, PR #26).

The plan's INC-03: "Agent tools call `BoardService` instead of returning intents; MCP surface secured
with MCP authorization (OAuth protected resource metadata), tools run as the requesting user, and
reduced to `navigate_boards` (HATEOAS traversal) plus `compose_board`; `BoardComposition` task resource
(`PROPOSED`, `APPLIED`, `REJECTED`, `UNDONE`); XState *assistant run* machine for the panel; help
catalog exposed as MCP resources plus `search_help`; *Ask the assistant* on any problem; semantic types
on gadget library entries."

Expected outcome (plan): "One request builds a full board, shown as a diff, applied atomically,
undoable. Tool count drops from 7 to 3 or fewer; tool selection accuracy measured before and after on a
fixed prompt set. Asking about an error returns an answer that cites its help page and offers its
remediation links."

## Goal and vision outcome

**Agents are first class users of the same resources** (plan, vision): the assistant stops describing
intents for the browser to guess at and acts on the server, as the person it works for, through the
same `BoardService`, `AccessPolicy`, and links a person's client uses. **No assumptions:** the agent
learns what it may do from links (`navigate_boards`), so fewer, more general tools replace one tool per
action, and a rule removed on the server is a tool option removed for the agent. **A change is a
proposal first:** a composition is shown as a diff, applied in one step, and can be undone.

## Split (Decision 1)

| Inc | Scope | Demo |
| --- | --- | --- |
| **03a** | Backend: the `BoardComposition` task resource with its lifecycle (`PROPOSED`, `APPLIED`, `REJECTED`, `UNDONE`) through `LifecycleEngine`; the diff; atomic apply, reject, undo, each with `If-Match` and links gated by state and `AccessPolicy`; in memory and PostgreSQL storage; a new problem, `composition-out-of-date`. The tool selection evaluation harness and its fixed prompt set, so the 7 tool baseline can be measured before any tool changes | `.http` walkthrough: propose a board, read its diff, apply, undo |
| 03b | Agent on real state: tools `navigate_boards`, `compose_board`, `search_help` call `BoardService` and `BoardCompositionService` as the requesting user; the 7 intent tools are removed; help pages as MCP resources; semantic types on gadget library entries and a backend gadget library; the agent module moves to Jackson 3; ADR on the HATEOAS MCP pattern | Backend test: a scripted model calls `compose_board`, a `PROPOSED` composition exists for the signed in user; a Viewer's `navigate_boards` offers no `compose_board` target |
| 03c | MCP authorization: `/mcp` needs a bearer token, `/.well-known/oauth-protected-resource` (RFC 9728) and `WWW-Authenticate` with `resource_metadata`; MCP tools run as the token's user | An MCP client without a token is refused with the metadata pointer; with a token, `navigate_boards` lists that user's boards only |
| 03d | Core and React: the XState *assistant run* machine; the panel shows a composition's diff with Apply, Reject, and Undo from its links; *Ask the assistant* on any problem; conformance scenario | Conformance: ask for a board, see the diff, apply, undo |
| 03e | Angular on the same machine and panel; sequences *compose a board* and *explain an error*; state SVGs for composition and assistant run; INC-03 summary report with the before and after tool selection numbers | Conformance passes in both hosts |

Tool selection accuracy needs a model to run (decision 9): the "before" run is possible as soon as 03a
merges, the "after" run once 03b merges.

## Scope of INC-03a

1. **The resource.** `/boardComposition` (TMF 630 style: `id`, `href`, `@type: BoardComposition`).
   - `POST /boardComposition` with `{ board?: { id }, proposal: { title, description?, rows: [ { id?,
     structure, gadgets: [ { id?, @type, title, column?, properties? } ] } ] } }` makes a `PROPOSED`
     composition. With `board`, it proposes a new shape for that board, from the board's current
     version (`baseVersion`); without, it proposes a new board.
   - `GET /boardComposition/{id}` and `GET /boardComposition` (the actor's own, newest first; fields,
     filtering, offset, limit as for boards).
   - `POST /boardComposition/{id}/apply`, `/reject`, `/undo`: no body. The composition's state is the
     precondition (decision 11), so no `If-Match` is needed. Each answers `200` with the composition
     and its `ETag` (the composition's version).
2. **The proposal is the whole board** (decision 2): its title, description, rows in order, and each
   row's gadgets by column, top to bottom. A row or gadget that carries the `id` of one on the board is
   that row or gadget, kept, moved, or changed; one without an `id` is new; one on the board that the
   proposal leaves out is removed.
3. **The diff.** Every representation carries `changes`, computed when proposed against the board at
   `baseVersion`: `retitleBoard`, `addRow`, `changeRowLayout`, `removeRow`, `addGadget`, `moveGadget`,
   `changeGadget` (title or properties), `removeGadget`, each with what it names (`row`, `gadget`,
   `from`, `to`). A new board's diff is its rows and gadgets added.
4. **Lifecycle.** `PROPOSED` accepts `apply` (to `APPLIED`) and `reject` (to `REJECTED`); `APPLIED`
   accepts `undo` (to `UNDONE`); `REJECTED` and `UNDONE` accept nothing. Hand written State pattern
   behind `LifecycleEngine` (ADR-0006), with a state diagram generated from it.
5. **Apply is atomic.** One save of the board: details, rows, and gadgets replaced by the proposal,
   version one higher, at `baseVersion` only. A board that has moved past `baseVersion` refuses with the
   new problem `composition-out-of-date` (409), whose remediation links are `current` (the board) and
   the composition. A new board is created by the apply, owned by the actor. The board's state must be
   editable (`board-read-only` otherwise). The composition records the board as it was before
   (`previous`) and the version the apply made (`appliedVersion`).
6. **Undo** puts back the details, rows, and gadgets of `previous` as one more change (a new version,
   not a rewind), only while the board is still at `appliedVersion` (`composition-out-of-date`
   otherwise). Undoing a composition that made a new board removes that board.
7. **Who may do what.** Proposing for an existing board needs `board:edit` on it; proposing a new board
   needs only to be signed in, as `POST /board` does. A composition belongs to its author: anyone else
   gets `resource-not-found` (ADR-0024). Apply, reject, and undo need `board:edit` on the board, and
   undoing a new board needs `board:archive`. Links: `self`, `arm:board` (once there is one), and
   `arm:apply`, `arm:reject`, `arm:undo`, each present only when the state accepts it and the actor may.
8. **Storage.** In memory by default; PostgreSQL on the `postgres` profile (Flyway `V6`, the proposal,
   changes, and previous board as JSONB). One port, both adapters pass one contract test.
9. **Evaluation harness.** A fixed prompt set (`backend/src/test/resources/agent/tool-selection/
   prompts.json`, 30 requests, each with the tools a correct answer calls for the intent tool set and
   for the INC-03 tool set) and `ToolSelectionEvaluation`, tagged `tool-eval` and left out of every
   default and CI run. It runs each prompt three times against whatever model the application is
   configured with, records which tools the model called, and writes the accuracy, the extra tool
   calls, and every miss to `target/tool-selection/`. `docs/agent/tool-selection.md` explains how to
   run it and holds the recorded numbers.
10. **Docs.** `docs/api/tmf630-conformance.md` (task resource), `docs/api/link-relations.md` and
    relation pages for `arm:apply`, `arm:reject`, `arm:undo`, `arm:board`, the composition state diagram,
    the help page for the new problem, the `.http` walkthrough.

## Out of scope of 03a

Anything the agent does (03b); MCP (03b, 03c); UI (03d, 03e); composition events (no listener needs
them yet; they arrive with their first consumer); expiring old proposals; a composition that targets
more than one board.

## Files and modules touched (03a)

| Area | Files |
| --- | --- |
| Board | `BoardComposition` (aggregate), `CompositionState` and its four records, `CompositionEvent`, `BoardCompositionLifecycle`, `BoardProposal`, `BoardChange`, `BoardDiff`, `BoardCompositionService`, `BoardCompositionController`, `BoardCompositionLinks`, `BoardCompositionRepository` with in memory and JDBC adapters; `Board.withShape` |
| Persistence | `V6__board_composition.sql` |
| Problem | `ProblemType.COMPOSITION_OUT_OF_DATE`, `docs/help/problems/composition-out-of-date.md` |
| Help | `docs/help/relations/{apply,reject,undo,board}.md` |
| Tests | lifecycle, diff, service, API, repository contract (both adapters), producing test for the problem, the evaluation harness |
| Docs | conformance, link relations, state diagram, walkthrough, `docs/agent/tool-selection.md`, INC-03a report |

## Tests that gate completion (03a)

`cd backend && ./mvnw -q test` (PostgreSQL included in CI); `check-svg.sh`; the user guide build (new
problem and relation pages); every other workflow green. The evaluation harness compiles in the default
build and is skipped there.

## Size

03a, as built: about 2,500 changed lines in all, so it ships as two pull requests (decision 12):
03a1, the composition resource, about 2,300 (production 1,150 with its teaching Javadoc, tests 460,
docs, help, the spec, and the report 700); 03a2, the evaluation harness, about 300 plus the prompt set's JSON.

## Scope of INC-03b

Branch `inc/03b-agent-on-real-state` from `a0b234e` (03a merged, PRs #27 and #28).

1. **Three tools** (`AgentTools`, ADR-0029) replace the seven intent tools:
   - `navigate_boards(href?)`: no href lists the boards the person may read, with the gadget types;
     a board's href gives its rows, gadgets with ids, and the hrefs of the links the person may follow;
     a composition's href gives its state and changes.
   - `compose_board(boardId?, title, description?, rows)`: proposes a whole board through
     `BoardCompositionService`; one per message. The panel gets a `board-composition` part with the
     composition's href (shown by 03d).
   - `search_help(question)`: the best three help pages for the question (`HelpSearch`), with their
     hrefs to cite.
2. **As the person.** The chat endpoint stays open to everyone and resolves whoever is signed in
   (`Optional<Actor>`); the tools run as that person (`ActingAs`), so every permission is checked against
   them. With nobody signed in, the reading and composing tools say so. A chat on a session needs the
   CSRF token, like any other change.
3. **Gadget library on the server.** The React host's `library.json` is on the backend's classpath;
   each entry gains `semanticTypes` (kpi, trend, comparison, composition, correlation, detail, narrative,
   media, decoration), in both hosts' copies, which a test keeps equal. Composed gadgets use only these
   types and are stored the way the hosts keep gadgets.
4. **Jackson 3** in the agent module; `jackson-databind` is no longer declared. The schema constrained
   property pass for `add_gadget` goes with that tool.
5. **The harness** signs in as Alice and makes the fixture's board for real, so the INC-03 tools are
   measured on real state.

## Out of scope of 03b

MCP authorization and help as MCP resources (03c); the panel showing and applying a composition, and the
hosts calling the chat through their proxy so the assistant knows who is signed in (03d). Until 03d the
in app assistant can answer and search help, but says it needs a sign in to read or change boards.

## Scope of INC-03c

Branch `inc/03c-mcp-authorization` from `41c42b6` (03b merged, PR #29).

1. **The MCP endpoints need a token.** `/sse` and `/mcp/message` join the signed in resources: a bearer
   token from Armature's issuer, or a session (with the CSRF token for a message sent on one).
2. **Protected resource metadata** (RFC 9728) at `/.well-known/oauth-protected-resource`, from Spring
   Security's own support, naming Armature's issuer; every 401 carries
   `WWW-Authenticate: Bearer resource_metadata="..."`.
3. **Tools as the token's person.** The MCP transport resolves the request's person on the request's
   thread and puts them in the MCP transport context (`ActingAs.MCP_ACTOR`); `AgentTools` takes them from
   there when the chat endpoint has not given one.
4. **Help as MCP resources:** every help page at `help://<section>/<slug>`, as markdown.

## Out of scope of 03c

Dynamic client registration for MCP clients (they use the existing `armature-cli` public client: device
flow, or authorization code with PKCE on a loopback address); the host's MCP Apps viewer signing in
(nothing in the hosts reaches it since 03b removed `show_board_summary`; it returns with 03d if needed).

## Scope of INC-03d

Branch `inc/03d-assistant-panel` from `9da2c9d` (03c merged, PR #30).

1. **The XState assistant run machine** in core (`idle`, `waiting`, `thinking`, `replying`, `failed`),
   driven by the turn's AG-UI events; the React panel takes *busy* and *thinking* from it instead of its
   own flags. Its diagram, `docs/architecture/state/assistant-run.puml`, is written by its test.
2. **The chat goes through the host's own address with the session** (`/api/agent/` joins the dev
   server's proxy, with the CSRF header), so the assistant acts as the person signed in. Someone not
   signed in can still chat (decision 14).
3. **The board composition card.** A `board-composition` ui part resolves to the composition's link; the
   card loads it, says each diff line in plain words (`describeChange`), and shows Apply, Reject, and Undo
   only where the composition's links offer them. After Apply or Undo the host pulls the boards again.
   A refusal, such as `composition-out-of-date`, shows as the problem's title and detail.
4. **Ask the assistant** on every problem the `ErrorPresenter` shows: it closes the dialog, opens the
   panel and sends the problem's title, detail, type, and code (`explainProblemPrompt`), so the
   assistant can find the help page with `search_help`.

## Out of scope of 03d

The Angular host (03e); the conformance scenario, which moves to 03e (decision 21); selecting a new
board when its composition is applied.

## Scope of INC-03e

Branch `inc/03e-angular-assistant`, from 03d.

1. **Angular on the same pieces:** the panel takes *busy* and *thinking* from core's assistant run
   machine, sends its chat through `ng serve`'s proxy with the session (`/api/agent` joins
   `proxy.conf.json`), and shows the same composition card (`app-board-composition-card`) with the
   same labels as React. Its `ErrorPresenter` gains *Ask the assistant*.
2. **Conformance in both hosts:** a proposed board shows its changes in plain words, Apply and Reject
   while proposed, only Undo once applied, and nothing after an undo; *Ask the assistant* on a sync
   conflict sends the problem to the panel.
3. **The flaky move scenario:** it read the gadget's position before the assistant panel pushed the
   board aside; it now opens the panel first and waits for the gadget to stop moving.
4. **Sequences** *compose a board* and *explain an error*.
5. **INC-03 summary** in the 03e report, with the tool selection numbers once the evaluation has a model.

## Decisions taken

1. **Split in five**, three backend and two UI parts, each with its own demo, to stay near the
   1,500 line guideline. The evaluation harness comes first so the baseline is measured on the tools as
   they are today.
2. **A composition proposes the whole board, not a list of edits.** The plan's outcome is "one request
   builds a full board"; describing an end state is easier for a small model than ordering edits, and
   the server derives the diff, so the person sees exactly what will change. Ids keep what stays.
3. **Apply replaces the board's shape in one save** at the version the proposal was made from, so a
   composition is applied whole or not at all, and never over a change it did not see.
4. **A stale composition is its own problem, `composition-out-of-date` (409),** not
   `board-version-conflict` (412): the caller sent no `If-Match` for the board, so a precondition
   failure would point at the wrong header. The remedy is to read the board and propose again.
5. **Undo is a new change, not a rewind.** Versions only ever go up (ADR-0021), so every client's sync
   keeps working; undo is refused once anyone else has changed the board.
6. **A composition is private to its author.** It is a person's (or their assistant's) draft; sharing
   drafts can come later. Others get `resource-not-found`, as for an unreadable board.
7. **Proposing needs `board:edit` on an existing board.** A proposal a person could never apply is
   noise, and refusing early tells the agent at once.
8. **No composition events yet** (decision 10 of SPEC-INC-02 applies: events arrive with a consumer).
9. **The evaluation runs against the configured model, outside CI.** It needs a model that answers: by
   default the local Ollama model (`qwen3.5:4b`, no cost, no key), or a hosted one with an API key.
   CI has neither, and a model's answers vary, so the harness is tagged and excluded like `live-model`.
   Running it is the step that waits on the owner: on their machine with Ollama, or with a key they
   provide.
10. **Each prompt counts as right only when the model calls exactly the expected tools** (no tool, for
    a question that needs none), so an extra, unasked for tool call counts against it, which is the
    failure MODEL_INTEGRATION.md describes. Three runs per prompt; the score is the share of runs that
    are right.
11. **A composition's transitions need no `If-Match`.** Its state is the precondition: `apply` works only
    on a `PROPOSED` composition, `undo` only on an `APPLIED` one, and the board's own version is checked
    against `baseVersion` or `appliedVersion`. Two transitions that race are settled by a compare and
    set on the composition's version; the loser is answered `transition-not-allowed`, because by then
    the composition is in another state. This keeps a third version conflict problem out of the
    catalog.
12. **03a ships as two pull requests.** Built, 03a came to about 2,500 lines. The harness has nothing in
    common with the composition resource, so it goes on its own (03a2). The composition part stays
    over the guideline: its domain, two storage adapters, API, and links have to land together to be
    demoable and tested end to end, and about a third of it is the teaching Javadoc the repository asks
    for. Splitting the PostgreSQL adapter off would leave the `postgres` profile unable to start.
13. **Tools act as the person through `ActingAs`.** Method security checks the authentication on the
    current thread, and a tool runs on the model client's thread, where there is none. `ActingAs` sets the
    person by their user id for the length of the call, so the same `@PreAuthorize` rules and
    `AccessPolicy` decide, and a person disabled meanwhile is refused.
14. **The chat stays open to everyone.** Requiring a sign in would break the hosts' panel until 03d moves
    the chat behind their proxy; instead a turn acts as whoever is signed in, and with nobody it can
    still answer and search help.
15. **Composed gadgets are stored as the hosts store gadgets** (`properties.gadget`, the library entry
    with its values; SPEC-INC-01d decision 10), starting from the library's defaults, with only the
    values for properties the gadget has. So a composed board renders in both hosts with no host change.
16. **A gadget the proposal keeps without a type or properties keeps its own.** Leaving them out means
    "unchanged", so moving a gadget never wipes its settings. This amends 03a's `BoardProposal`.
17. **Help is searched by words, not meaning.** The catalog is small and hand written; a page found by
    its words is easy to check, and the wrong page is worse than none. Help as MCP resources moves to
    03c, with the rest of the MCP surface.
18. **MCP clients use the issuer's existing public client** (`armature-cli`) rather than dynamic client
    registration. The metadata names the issuer and its discovery document lists the device flow and
    PKCE; registering clients at run time waits until a client needs it.
19. **The person is resolved on the request's thread** and carried in the MCP transport context, rather
    than copying Spring Security's context to the tool's thread: the transport context is the MCP SDK's
    own way to pass request data to a tool, and the tool still re-checks every permission through
    `ActingAs`.
20. **The whole MCP server needs a token,** the MCP Apps and the help resources included: what a client
    may see starts with who it is, and there is no anonymous MCP client to serve.
21. **The composition conformance scenario lands with the Angular card in 03e.** The suite runs every
    host and allows no host specific branches, so a scenario only React passes would fail the Angular
    job for one part; 03d's card is covered by core's tests and the React build.
22. **Ask the assistant sends words, not the problem object.** The prompt is what the person saw plus the
    type and code, so it reads naturally in the conversation and the agent needs no new request field;
    the help search finds the page from the type's slug and title.
