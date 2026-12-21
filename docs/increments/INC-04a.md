# INC-04a: Data source strategies on the server

Spec: [`.work/specs/SPEC-INC-04.md`](../../.work/specs/SPEC-INC-04.md), the INC-04a section, with
decisions 1 to 5 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch:
`inc/04a-data-sources`, from `main` at `6f4b5cb` (INC-03 complete, PR #32).

## 1. Goal and vision link

Give every gadget one way to get its data: it names a data source by `@type`, and the server fetches
and shapes it. Serves **consolidation** (a board can show data from any system Armature can reach) and
**Open/Closed** (a new kind of source is a new class, nothing else changes), the plan's measure for INC-04.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Port and registry | `DataSourceStrategy` (secondary port) and `DataSourceRegistry`, built by Spring from every strategy bean; two beans with one `@type` stop startup |
| Strategies | `StaticJsonSource` (`value`); `RestSource` (an endpoint from `/api/endpoints` plus `path`, credential applied on the server, 3 s connect and 10 s read timeouts, no redirects) |
| Allowed addresses | An address starting with `/` is this backend's own; any other needs its host in `armature.datasource.allowed-hosts` (empty by default, `ARMATURE_DATASOURCE_ALLOWED_HOSTS`), the SSRF mitigation SPEC-73 asked for |
| Shaping | `select` (JSON Pointer) and `map` (one object per element, members by JSON Pointer), applied after any strategy by `GadgetDataService` |
| Resource | `GET /gadgetInstance/{id}/data` (`GadgetData`: `value`, `dataSource`'s `@type` and `updateMode`, `fetchedAt`), ETag from the value's hash, `304` on `If-None-Match`; read access as for the gadget |
| Link | `arm:data` on a gadget instance exactly when it has `properties.dataSource` |
| Problems | `data-source-invalid` (422, with the gadget as `gadgetInstance`) and `data-source-unavailable` (502, with `retry`), with help pages |
| Teaching | Pattern annotations and Javadoc; the data source example in `docs/patterns/strategy-registry.md`; `DataSourceOpenClosedTest`; skill `armature-add-data-source` |

`EndpointStore` gained a package private read of an endpoint's credential for `RestSource`; the
endpoint API is unchanged and still never returns the credential.

## 3. Diagrams changed

The module diagrams: the data source module now depends on board, identity, patterns, and problem
(`module-datasource`, `components`). `ModuleDocumentationTest` now sorts the modules inside each diagram
as it already sorted relationships, because the Documenter lists them in a different order on each run,
which made the diagram check fail on files nobody changed; the module diagrams were rendered once more
in the new order. The data source component C4 view comes with 04e, once the event
stream and the demo services it shows exist.

## 4. Decisions

Decisions 2 to 5 in the spec: the source lives on the gadget as `properties.dataSource`; an address
allow list rather than a general proxy; shaping after the strategy, not in it; fetching on the server.

## 5. Evidence

- `GadgetDataApiTest` (6): a static source answers its value with a stable ETag and `304`; a REST
  source is read on the server with its header credential and shaped by `map`; a gadget without a source
  has no `arm:data` and answers `resource-not-found`; another organization's user cannot read the data;
  an address outside the allow list (a cloud metadata address) and an unknown `@type` give
  `data-source-invalid` with pointers; a source answering 500 gives `data-source-unavailable` with
  `retry`.
- `DataSourceOpenClosedTest` (2): no strategy depends on another; nothing but the registry depends on
  a strategy.
- `ProblemCatalogTest`, `PatternCatalogTest`, `ModularityTest`, `ApiPathTest` pass; the full backend
  suite passes locally on Linux.
- `check-svg.sh`: all diagrams up to date.
- GitHub checks: on the pull request.

## 6. Not done and why

- **Updates while a board is open** (`updateMode` `push` and `poll`): 04c, with the event stream. Until
  then `updateMode` is stored and reported but nothing acts on it.
- **Mock services and their endpoints:** 04b.
- **Endpoints are still kept in memory** (SPEC-73's starting point): they go when the backend restarts.
  Moving them to PostgreSQL is a candidate for INC-06, when capabilities contribute their endpoints.
- **The web hosts** do not use the link yet: 04d and 04e.

## 7. Next increment's entry criteria

04b (demo services) starts from this merge with every check green.
