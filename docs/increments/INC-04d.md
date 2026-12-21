# INC-04d: Gadget elements and the core clients

Spec: [`.work/specs/SPEC-INC-04.md`](../../.work/specs/SPEC-INC-04.md), the INC-04d section, with
decisions 9 and 10 (amended) taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md).
Branch: `inc/04d-elements`, from 04c (PR #35).

## 1. Goal and vision link

Write each built in gadget once, as a custom element every host renders unchanged (ADR-0015), and give
the hosts what they need to feed it live data. Serves **deliver anywhere** (one gadget implementation for
React, Angular, and the hosts to come) and **consolidation** (the elements draw what the data sources
read).

## 2. What was built

| Piece | Contents |
| --- | --- |
| `@armature/elements` | New package (Lit 3, Chart.js 4, both in the dependency policy): `armature-bar-chart`, `-line-chart`, `-area-chart`, `-pie-chart`, `-bubble-chart`, `-number-card`, `-statistic`, `-table`, `-video`, `-illustration` |
| Contract | Properties `config` (property values by key) and `data` (the data source's value, which wins over inline `chartData` or `tableData`); `--app-*` theming and `::part`; `GADGET_ELEMENTS` and `defineGadgetElement(componentType)`, each element in its own chunk |
| Pure parts | `values.ts` (reading config and data: series, statistic, table, YouTube id, illustration id) and `chart-config.ts` (config and data to Chart.js configuration), tested with `node --test` |
| Core: data | `GadgetDataClient` (follows `arm:data` with the session, remembers ETags so an unchanged value is a `304`); `BoardEventStream` (one `EventSource` per board for the page, events fanned out to every follower, closed after the last) |
| Core: gadgets | `hostGadgetOf` gives the host's gadget its `dataSource` and `dataLink` (data href and board); `gadgetProperties` keeps the source when the gadget is saved, and makes a polled `RestSource` of an endpoint chosen in the endpoint picker |
| Core: sync | `HostSync.gadgetData()` and `HostSync.boardEvents()` |
| CI | `Web elements` workflow: build and test on Linux and Windows |

## 3. Diagrams changed

None; the data source component view comes with 04e.

## 4. Decisions

- **9:** the element is the gadget's body; the card stays each host's.
- **10, amended:** ten of the eleven built in gadgets are elements. The text gadget renders markdown,
  which needs a sanitizer; the React host uses DOMPurify, which the dependency policy does not list, so
  the text gadget stays in each host until the policy names one for the elements.
- Elements validate what reaches the page: a video frame is rebuilt from an 11 character YouTube id, an
  illustration path from a plain id.
- A gadget with neither data nor inline data shows a sample, as the host components did, so a gadget just
  placed shows what it will look like.

## 5. Evidence

- Elements: `npm test`, 10 tests (config and data reading, Chart.js mapping for all four chart kinds).
- Core: `npm test`, 129 tests, 5 of them new (data client with ETag and problems, stream fan out and
  close, data source carried and kept on save, endpoint picker); `catalog:check` up to date.
- The React and Angular hosts build against the changed core.
- GitHub checks: on the pull request.

## 6. Not done and why

- **The hosts rendering the elements and following the stream:** 04e, with the conformance scenario and
  the removal of Recharts and ngx-charts.
- **Rendering the elements in a browser in this package's own tests:** the conformance suite (Playwright)
  renders them in both hosts in 04e, which is where the plan puts it.
- **The text gadget:** see decision 10.

## 7. Next increment's entry criteria

04e (hosts on the elements) starts from this merge with every check green.
