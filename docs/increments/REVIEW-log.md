# Review log

A running record of the feature by feature review that started on 2026-12-28, after INC-16. Each entry says what was
checked, what was changed (with its pull request), and what was found but left alone. Changes are small, one per pull
request, and merge on green checks as [ADR-0025](../adr/0025-increments-proceed-without-approval.md) allows. Items the
owner is handling in the owner's own sessions, and the pre-release steps in [INC-10f](INC-10f.md), are not touched here.

Branches are named `review/<short-name>`. There is no spec per change; the entry below is its record.

## How each area is checked

1. Run its tests (backend `./mvnw -q test -DexcludedGroups=live-model,tool-eval,postgres`, `web/packages/core` and
   `web/packages/elements` `npm test`, the React build; the Angular tests and the conformance suite run in CI).
2. Read its code, help topics, and OpenAPI description side by side, looking for bugs, gaps between the React and Angular
   hosts, rough edges, and docs that say something the code does not do.
3. Fix one small, clear thing at a time. A change to how a feature should behave is a product decision for the owner,
   so it is written down here instead.

## Baseline (2026-12-28, main at PR 104)

- Backend: 566 tests pass. Web core: 190. Web elements: 28. The React host builds. Every check on main is green.
- Every problem type has a help page and the other way round (already guarded by `ProblemCatalogTest`).

## Entries

### 1. Board streams end when the server stops

- **Checked:** event streams (`/eventStream`), how the server shuts down.
- **Found:** every backend test run ended with Surefire killing its JVM 30 seconds after the tests had finished. The web
  server's graceful shutdown waits for requests still in progress, and an open board stream is one, so the server waited
  out the whole shutdown timeout. A deployed server does the same while any browser has a board open.
- **Changed:** `EventStreamController` keeps the streams it has open and ends them all when the application context
  closes, which Spring announces before graceful shutdown begins. Browsers reconnect with `Last-Event-ID` by themselves.
  New test: `EventStreamTest.shuttingDownEndsOpenStreamsSoTheServerDoesNotWaitForThem`.
- **Not fixed:** the test run still waits once. The demo's own MCP client keeps a stream open to the demo status map
  server in the same application, and closing that server early blocked in a trial. That is demo only, and left for a
  later entry.
