# INC-05d: The `present_chart` dashboard path, and INC-05 as a whole

Spec: [`.work/specs/SPEC-INC-05.md`](../../.work/specs/SPEC-INC-05.md), the INC-05d section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/05d-present-chart`, from 05c
(PR #40).

## 1. Goal and vision link

Finish INC-05: the last open item in the plan's scope, "finish the `present_chart` dashboard path", and
the sequence the plan asked for. A chart an outside MCP host draws with `present_chart` and the person
wants on their dashboard is now pinned there, the same way an answer in the panel is. Serves **return to
information** and **deliver anywhere** (an answer reaches the board from Armature's own panel or from any
MCP host).

## 2. What was built

| Piece | Contents |
| --- | --- |
| `present_chart` | When the elicitation answers *dashboard gadget* and the MCP request carries a signed in person (INC-03c), the chart becomes an answer whose data source is the chart's own data (`StaticJsonSource`: `{name, value}` rows for bar and pie, series for area), pinned through `PinnedAnswerService` to the board the person last pinned to, else a new *Pinned answers* board. The structured content gains `pinnedAnswer` (`href`, board id and title), or `pinRefused` with the reason; the text result says which. The chart renders either way |
| Charts app | `charts.html` shows where the chart was pinned, or why not, under its title |
| Modules | `mcpapp` may now depend on `answer`, `board`, `identity`, and `problem` |
| Sequence | [Ask, answer, pin, return](../architecture/sequences/ask-answer-pin.svg), from the classes that run it: ask and answer from a data view, pin through `arm:pin`, and return after a pushed change |
| Docs | The plan's example sequence points at the real one and says how it differs; the answers component view gains `ChartsApp` and the outside MCP host |

## 3. Diagrams changed

New: sequence `ask-answer-pin`. Changed: component view `answers`, modules overview, module `mcpapp`.

## 4. Decisions

None new. `present_chart` pins with the default board rule (decision 6), since an outside MCP host has no
board on screen; that is the case the rule was written for.

## 5. Evidence

- `PresentChartPinTest` (real port, the MCP SDK's client with a bearer token, answering the elicitation):
  a dashboard answer pins *Tickets by team* to Dave's new *Pinned answers* board as a bar chart, `FRESH`,
  with the chart's rows as its value; a conversation answer pins nothing; an area chart keeps every series.
- The whole backend suite passes locally; GitHub checks on the pull request.

## 6. Not done and why

- **The chart's data is a snapshot:** a chart drawn from numbers the model supplied has no source to
  refresh from, so its pinned answer stays as drawn. It is still a pinned answer (it can be found, listed,
  and later sent by INC-09), and a chart drawn from a data view in a later increment would stay live.
- **The React and Angular hosts never call `present_chart` with arguments** (their MCP App card loads a
  tool with none), so this path is for outside MCP hosts. The panel's own way to pin is the answer card
  (05c).

## 7. INC-05 summary

The assistant now answers questions with live data, and an answer can be pinned to a board, where the
server keeps it current by itself.

| Part | PR | What it added |
| --- | --- | --- |
| 05a | #38 | Data views (a named data source and query, contributed by the demo for its four services); the `answer` module and `/answer`; the fourth tool, `answer_with_gadget` |
| 05b | #39 | `POST /answer/{id}/pin` (`arm:pin`); `PinnedAnswer` (`/pinnedAnswer`, `arm:refresh`) with the lifecycle `FRESH`, `STALE`, `REFRESHING`, `FAILED`; refresh on a pushed change, on age, and on request, as the person who pinned; three events with schemas; problem `answer-already-pinned`; the state diagram |
| 05c | #40 | Core's `AnswerClient` and the `answer` part; the answer card with *Pin to board* in React and Angular; conformance scenario in both hosts |
| 05d | this | `present_chart` pins a dashboard chart as an answer; the sequence *ask, answer, pin, return* |

**The plan's measure:** "Ask a question, pin the answer, change the mock data, and the pinned gadget shows
the new value." It holds and is tested twice: `PinAndReturnTest` on the server (ask *"Is my fiber up?"*,
pin, start the outage, and the pinned answer turns `Down` with nobody asking again) and the conformance
scenario in both hosts (Pin from the card, then the pinned gadget follows a data change).

**Try it:** run the backend and a host, sign in as `alice@example.com`, open the assistant, and ask
*"Is my fiber up?"* (this needs a model, as every chat does). Press *Pin to board* on the answer, then
`curl -X POST http://localhost:8080/demo/scenario/outage`: the pinned gadget turns to Down without a
reload, and `GET /pinnedAnswer` shows it refreshed.

**Measurements not run:** the assistant now has four tools. Tool selection was not measured again, as the
owner asked on 2026-12-21 not to have work that needs a local model run for now;
`docs/agent/tool-selection.md` says what to add when it is.

**Waiting on the owner, unchanged:** turning on GitHub Pages (Settings, Pages, source GitHub Actions)
publishes the user guide, which now has the five new link relation pages and the `answer-already-pinned`
problem page.

## 8. Next increment's entry criteria

INC-06 (capability manifests) starts from this merge with every check green. Data views are the natural
first `contributes` entry for the four demo capabilities.
