---
name: armature-add-data-source
description: Add a kind of data source to Armature (a DataSourceStrategy registered by @type, its tests, and its docs), for example an MCP tool, a peer agent, a database, or a file. Use when gadgets need data from somewhere the existing sources (StaticJsonSource, RestSource) cannot reach.
---

# Add a data source

A gadget names its data source by `@type` in `properties.dataSource`, and the backend reads it
through `GET /gadgetInstance/{id}/data` (SPEC-INC-04). A new kind of source is one new class; no
gadget, host, registry, or other strategy changes. `DataSourceOpenClosedTest` fails if that stops
being true.

## First, check you need one

- Data behind an HTTP API that answers JSON is a dataset (Configuration, Datasets) on an endpoint
  (Configuration, Endpoints), or a `RestSource` in a manifest. Shape it with `select`, then `map` or
  `summarize`; do not write a strategy for a new JSON layout.
- Fixed numbers are a `StaticJsonSource`.
- A new strategy is for a new way of reaching data (MCP, A2A, a message queue), not a new address.

## Steps

1. **Name the `@type`**, ending in `Source` (`McpToolSource`). Decide the members it reads besides
   the shared ones (`@type`, `updateMode`, `pollSeconds`, `select`, `map`), and write them down in
   its Javadoc.
2. **Write the strategy** in `backend/src/main/java/com/addf/backend/armature/datasource/`:
   a Spring `@Component` implementing `DataSourceStrategy`, returning its `@type` from `type()`.
   - Read your members from `DataSourceSpec` (`text`, `object`, `json()`).
   - Throw `DataSourceInvalidException(reason, pointer)` for a configuration you cannot use, with a
     JSON Pointer relative to the data source object (`/endpoint/id`).
   - Throw `DataSourceUnavailableException(reason)` when the source does not answer.
   - Return the raw answer; `GadgetDataService` shapes it.
   - Never refer to another strategy or to `DataSourceRegistry`; never branch on `@type`.
   - Anything that leaves the process obeys the same rule as `RestSource`: no address that is not
     this backend's own or on `armature.datasource.allowed-hosts`, no redirects followed.
3. **Teaching format.** `@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "ConcreteStrategy",
   doc = "docs/patterns/strategy-registry.md")` and Javadoc with the headings Pattern, Principle,
   Why here, How to extend, See also. Then regenerate the pattern catalog:
   `./mvnw -q test -Dtest=PatternCatalogTest -Dpatterns.write=true`.
4. **Tests.** An API test like `GadgetDataApiTest`: place a gadget with your source, follow its
   `arm:data` link, check the value; one test per problem your source raises. Stand in for the
   outside system inside the test (a local server or a fake), never a real network service.
5. **Docs.** Add your strategy to the ConcreteStrategy row of the data source example in
   `docs/patterns/strategy-registry.md`, and to the data source component diagram in
   `docs/architecture/c4/` (rerender with the repository's render script).
6. **Checks.** `cd backend && ./mvnw -q test`. Then name the increment report section that
   records the new source.

## Done when

- `GadgetDataApiTest` style tests pass for the new `@type`.
- `DataSourceOpenClosedTest`, `PatternCatalogTest`, and `ModularityTest` pass.
- No existing strategy, gadget, or host file changed.
