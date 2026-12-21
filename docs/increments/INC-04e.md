# INC-04e: Both hosts on the elements, and INC-04 as a whole

Spec: [`.work/specs/SPEC-INC-04.md`](../../.work/specs/SPEC-INC-04.md), the INC-04e section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/04e-hosts-on-elements`,
from 04d (PR #36).

## 1. Goal and vision link

Finish INC-04: both web hosts draw the built in gadgets with the shared elements, feed them their data
source's value, and redraw them when the board's stream says it changed. Serves **consolidation** (the
demo board shows four systems, live) and **deliver anywhere** (one gadget implementation, unchanged in
every host).

## 2. What was built

| Piece | Contents |
| --- | --- |
| React | `ElementGadget`: the host's `GadgetCard`, with the gadget's element as its body; config from the property pages, data through `HostSync.gadgetData()`, read again on `gadget.data.changed` (or `reset`) from `HostSync.boardEvents()`. The registry maps every `GADGET_ELEMENTS` entry to it; ten gadget components removed |
| Angular | `ElementGadgetComponent` (standalone, `CUSTOM_ELEMENTS_SCHEMA`) doing the same inside `mat-card` and the host's gadget header; ten gadget components removed |
| Both | `/eventStream` added to the dev server proxies; `IGadget` carries `dataSource` and `dataLink`; the text gadget keeps its own component (decision 10, amended in 04d) |
| Dependencies | `recharts` (React), `@swimlane/ngx-charts` and `@types/d3` (Angular) removed, as the dependency policy said; `@armature/elements` installed like core |
| CI | The React, Angular, conformance, and end to end workflows build `@armature/elements` before the host |
| Conformance | *A gadget bound to a data source shows its value and follows a change* (both hosts): a table shows its inline rows, then its data source's rows once the gadget has a source, then the new value after a `gadget.data.changed` |
| Docs | Component view [data sources](../architecture/c4/data-sources.svg); sequence [gadget data fetch](../architecture/sequences/gadget-data-fetch.svg); the web layers view and dependency audit updated; the plan's policy row says retired |

## 3. Diagrams changed

New: `c4/data-sources`, `sequences/gadget-data-fetch`. Changed: `c4/web-layers-target`.

## 4. Decisions

None new; 9 and 10 (amended) are carried out here.

## 5. Evidence

- React: `npm run build` and `npm run lint` (no new warnings); Angular: `ng build`.
- Core: 129 tests pass; the fake board server can change a gadget's properties on the server for the
  conformance scenario.
- The conformance suite type checks; it renders both hosts in CI on the pull request (this workspace
  cannot download a browser).
- GitHub checks: on the pull request.

## 6. Not done and why

- **Chart options the old libraries had and Chart.js does not without a plugin:** data labels on bars
  (`chartShowDataLabel`), gradients (`chartGradient`), and exploded pie slices are read but not drawn.
  Values show in tooltips. Adding the Chart.js data labels plugin needs a policy row.
- **The text gadget** stays in each host (decision 10).
- **Choosing a data source in the gadget's configuration:** the endpoint picker on the bar chart now makes
  a polled `RestSource`; a full data source editor (`select`, `map`, update mode) belongs with capability
  manifests (INC-06), where capabilities contribute their own sources.
- **Dependency audit items carried to INC-06:** Karma's replacement, MUI majors, `@dnd-kit`, `react-ace`,
  zone.js, and the Angular `initial` budget.

## 7. INC-04 summary

Gadgets now read live data from the four demo services, through data sources the server fetches, and
both web hosts draw them with one shared set of gadget elements.

| Part | PR | What it added |
| --- | --- | --- |
| 04a | #33 | `DataSourceStrategy` and its registry; `StaticJsonSource` and `RestSource` (allow listed addresses, credentials on the server); `select` and `map`; `GET /gadgetInstance/{id}/data` and `arm:data`; problems `data-source-invalid` and `data-source-unavailable`; skill `armature-add-data-source` |
| 04b | #34 | Fiber, 5G, Device Management, and Billing as TMF shaped mock services under `/demo`; the outage scenario; their endpoints; Alice's *Customer services* board |
| 04c | #35 | `GET /eventStream?board={id}`: `gadget.data.changed` and `board.lifecycle`, replay by `Last-Event-ID`, one notice per gadget per second, `push` and `poll` update modes |
| 04d | #36 | `@armature/elements` (Lit, Chart.js), ten gadgets as custom elements; core's gadget data client and board event stream |
| 04e | this | Both hosts on the elements and the stream; Recharts and ngx-charts gone; conformance scenario; component view and sequence |

**The plan's measure:** "adding `RestSource` required no edit to `StaticJsonSource` or the gadget host."
It holds and is enforced: `RestSource` was added beside `StaticJsonSource` with neither knowing the
other, and `DataSourceOpenClosedTest` fails if any strategy refers to another or anything but the
registry refers to a strategy. The hosts never see a strategy: they follow `arm:data` whatever the
source is.

**Try it:** run the backend and a host, sign in as `alice@example.com`, open *Customer services*, then
`curl -X POST http://localhost:8080/demo/scenario/outage`: the fiber statistic turns to Down, the 5G
usage line gains two spiking days, and the routers show failover, without a reload. `billed` and
`credited` move the charges.

**Waiting on the owner, unchanged:** turning on GitHub Pages (Settings, Pages, source GitHub Actions)
publishes the user guide, which now includes the two new problem pages and the `arm:data` relation.

## 8. Next increment's entry criteria

INC-05 (ask, answer, pin, return) starts from this merge with every check green.
