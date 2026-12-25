# INC-06b: Contributions on the server, and the four demo capabilities

Spec: [`.work/specs/SPEC-INC-06.md`](../../.work/specs/SPEC-INC-06.md), the INC-06b section, under
[ADR-0025](../adr/0025-increments-proceed-without-approval.md). Branch: `inc/06b-contributions`, from 06a
(PR #42).

## 1. Goal and vision link

A registered capability now changes what Armature offers: its gadget types join the library, its data
sources become data views the assistant answers from, its endpoints reach the endpoint store, and its help
joins the catalog. Disabling it takes them away, and a gadget left on a board says why it is empty. The four
demo services are the first four capabilities, so the demo proves **consolidation** instead of asserting
it: the services are manifests in `capabilities/`, not Java code in the demo module.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Ports, owned by the extended modules | `GadgetTypeProvider` and `GadgetTypeContribution` (agent), `HelpPageProvider` (help), `DataSourceGuard` (datasource); `DataViewProvider` is now read on every lookup. No module depends on `capability`; it depends on them (decision 6) |
| `capability` module | `CapabilityContributions` (Adapter: data views, gadget types, help pages of live capabilities), `CapabilityGuard`, `CapabilityEndpoints`, `ActivationEvents`, `ActivationCheck`, `CapabilityFolder`; the registry refuses an endpoint, data source, or gadget type another capability already contributes, a gadget type named like a built in one, and a base type that is not built in |
| Gadget library | `GadgetLibrary` merges `library.json` with contributed types: a contributed type is its base entry with its own `type`, words, defaults, `capability`, `helpTopic`, and `dataSource`, and `componentType` stays the base (decision 10). `GET /gadgetType` and `GET /gadgetType/{id}` (TMF 630 query rules). The assistant may name a contributed type; its gadget is drawn by the base element |
| Help | `CompositeHelpCatalog` (Composite, the new pattern page [`composite.md`](../patterns/composite.md)) serves contributed pages at `/help/capabilities/<capability>-<slug>` |
| Activation | `onStartup` (when ready, or at a later registration), `onBoardOpen` (the stream module publishes `BoardStreamOpened`), `onAsk` and `onAsk:<word>` (the agent publishes `AssistantAsked` before it builds the prompt), and the implicit `onDataSource:` (the guard activates an inactive capability on its first read). Activating activates dependencies first, then reads each endpoint's `health` path through `RestSource`; a failure is `FAILED` with why |
| Placed gadgets | A source that names a capability is read only while that capability contributes; otherwise `capability-unavailable` (503, link `capability`). Nothing on a board is deleted (decision 11) |
| Demo | `capabilities/{fiber,5g,devices,billing}/manifest.json` with help pages beside them; the build copies them to the classpath and `DemoCapabilities` registers them as the platform when the application has started (upgrading on a newer version). `DemoDataViews` and the endpoint seeding in `DemoSetup` are gone; the *Customer services* board reads through the capabilities |
| Docs | Problem page `capability-unavailable`; component view [capabilities](../architecture/c4/capabilities.svg); the answers view points at the capability contributions; `capabilities/README.md` |

## 3. Diagrams changed

New: component view `capabilities`, pattern diagram `composite`. Changed: component view `answers`, modules
overview, modules `agent`, `capability`, `demo`, `help`.

## 4. Decisions

Spec decisions 6 to 12 are carried out here. One decision taken while building it:

- **The demo manifests declare no `health` path.** The demo services run inside the backend, so a health
  read can only fail when the backend has no port of its own, as in the test suite's shared context, where it
  would mark the demo capabilities `FAILED` for every later test. `health` is tested with a capability of the
  test's own (`CapabilityContributionsApiTest`), and a real service's manifest should declare it.

## 5. Evidence

- `CapabilityContributionsApiTest`: a registered capability's type is in `/gadgetType` (drawn by
  `StatisticComponent`, bound to its source), its view is in the catalog, its page is at
  `/help/capabilities/...`; a gadget reading its source activates it; disabled, all three go and the placed
  gadget answers `capability-unavailable`, and enabled again it reads again. `onAsk:<word>` and `onBoardOpen`
  activate exactly the capabilities that list them; an endpoint whose health read is refused, and a missing
  dependency, leave the capability `FAILED` with why and `arm:retry`; a manifest taking another capability's
  data source, a built in type name, or an unknown base type is refused.
- `GadgetLibraryTest`: a contributed type is its base with its own name, defaults, and data source.
- The demo's real port tests (`AnswerWithDataTest`, `PinAndReturnTest`, `DemoServicesTest`, `EventStreamTest`)
  pass unchanged, now through the four capabilities.
- The backend suite passes locally (314 tests) except `ModuleDocumentationTest`, as in 06a (local JDK only);
  GitHub checks on the pull request.

## 6. Not done and why

- **Commands, menus, and settings** are 06c; the web hosts 06d and 06e.
- **MCP help resources** list the help catalog once, at startup, so contributed pages are reachable through
  `search_help` and `/help/capabilities/...` but not listed as MCP resources until a restart. Listing them as
  they change needs the MCP SDK's resource change notifications, which belongs with MCP capabilities (INC-07).
- **Contributed endpoints are kept in memory**, as every endpoint still is (SPEC-73); they are written again
  from the registry at every start, so a capability kept in PostgreSQL gets its endpoints back.
- **The *Customer services* board still uses the built in gadget types** for its four gadgets, as before;
  the contributed types appear in the library for new gadgets.

## 7. Next part's entry criteria

06c (commands, menus with `when`, and configuration) starts from this merge with every check green.
