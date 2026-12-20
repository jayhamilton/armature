# INC-01d1: The local first board engine (core) and client chosen ids

Spec: [`.work/specs/SPEC-INC-01d.md`](../../.work/specs/SPEC-INC-01d.md), part 1 of 4, with its decisions
taken as recommended under [ADR-0025](../adr/0025-increments-proceed-without-approval.md); the build
amendments are listed at the spec's end. Branch: `inc/01d1-sync-engine`, from `main` at `f06f3e3`.

## 1. Goal and vision link

Give every host one framework free engine for the plan's principle 6: edits change a local copy at once,
join an outbox, and are sent in the background with `If-Match`; offline is a state; a stale change is the
`board-version-conflict` problem, which the person resolves by reloading or reapplying. Serves **Deliver
anywhere** (a board made on one device reaches another) and **No assumptions** (what to do about an error
comes from the problem's links). The hosts start using it in INC-01d2 and INC-01d3.

## 2. What was built

### `@armature/core` (version 0.2.0)

| Module | Contents |
| --- | --- |
| `problem/` | `Problem`, `ProblemError`, `readProblem` (any error response becomes one shape), and `presentProblem`, the framework free half of `ErrorPresenter`: title, detail, field errors, and the problem's links as actions, the remedy first |
| `json-patch/` | `applyPatch`: RFC 6902 written in house, all six operations, the input never changed |
| `boards/board-api.ts` | `BoardApi` over the board resources: lists with paging, reads with the board version from `ETag`, and changes sent with `If-Match`; credentials (a bearer token, or the session plus the CSRF header) are given to it |
| `boards/board-store.ts`, `memory-board-store.ts` | The `BoardStore` port (local copies and the outbox) and its in memory adapter, with a contract ready for IndexedDB |
| `boards/board-changes.ts` | `CHANGE_KINDS`: eight kinds of change, each with how it changes the local copy and the request that makes it on the server |
| `boards/board-sync.ts` | `BoardSync`: edits, `flush`, `pull`, `reload`, `reapply`; standalone with no backend |
| `boards/sync-machine.ts` | The XState *sync* machine: `idle`, `syncing`, `offline`, `conflict`, `error` |

### Backend

- `POST /board` (and its rows), `POST /board/{id}/row`, and `POST /gadgetInstance` accept an optional UUID
  `id`. A create sent again with its id answers `200` with what exists, before `If-Match` is checked; an id
  in use elsewhere, or not a UUID, is `400 invalid-request` (`ClientIds`, `Created`).
- Deleting a row or a gadget instance answers `204` with the board's new `ETag`.

### Patterns

Adapter (`BoardStore`, `MemoryBoardStore`), Strategy with registry (`CHANGE_KINDS`), and State (the sync
machine, now a second example on `docs/patterns/state.md`). The TypeScript catalog regenerated.

## 3. Diagrams changed

| Diagram | Change |
| --- | --- |
| [Board sync](../architecture/sequences/board-sync.svg) (new) | Offline edits sent on reconnect, a pull on another device, and a conflict reapplied |

## 4. Decisions

- [ADR-0027](../adr/0027-local-first-sync-protocol.md): clients choose ids, the outbox holds change kinds,
  pull until INC-02's event feed, and the store is a port tested in a browser from 01d2.
- SPEC-INC-01d decision 1: 01d runs as four parts (core, React, Angular, user guide).
- XState joins core's dependencies (in the plan's policy; dependency audit updated).

## 5. Evidence

- `web/packages/core`: `npm run build`, `npm test` (**80 tests, 0 failures**), `npm run catalog:check`.
- `cd backend && ./mvnw test` on Linux with Docker: **247 tests, 0 failures, 0 skipped** (244 before).
- Both hosts build with the new core (`npm run build` in React, `ng build` in Angular); neither uses the
  engine yet.
- `docs/architecture/check-svg.sh`: all 27 diagrams up to date.

| Test | Shows |
| --- | --- |
| `board-sync.test.ts` (7) | Two browsers and one server: a board made offline is sent on reconnect and pulled by the other; a create sent twice is harmless; a stale change is a conflict that `reapply` sends on the new version; `reload` takes the server's copy; one refused board does not stop the others; rows and gadgets move, go, and a delete reaches the other browser; standalone makes no request |
| `sync-machine.test.ts` (5) | Every state and the way out of it |
| `json-patch.test.ts` (12) | RFC 6902 appendix A examples, and that the input is not changed |
| `problem.test.ts` (4), `board-api.test.ts` (4), `memory-board-store.test.ts` (4) | Problems read and presented; headers, paging, and versions; the store contract |
| `ClientChosenIdApiTest` (3) | Chosen ids on all three creates, repeats answered `200` even from an older version, ids in use refused, new `ETag` on deletes |

## 6. Not done and why

- **No host uses the engine yet,** and there is no IndexedDB adapter, migration from `localStorage`, sign in
  from the hosts, status indicator, or drawn `ErrorPresenter`: INC-01d2 (React) and INC-01d3 (Angular).
- **Keep mine as a copy:** with the React host, where it can be shown.
- **Live updates from other devices:** a pull until INC-02's domain events give the SSE feed.
- **The `fake-indexeddb` stand in was not added;** the IndexedDB adapter will be tested in a real browser.
- **Size: over the guardrail.** About 2,270 changed lines excluding SVG and lock files: 1,185 TypeScript
  (about a third of it TSDoc), 191 Java, 726 tests, 164 docs. The spec's stop line was 2,000; its named
  cut would have saved under 200 lines, so I kept the engine whole (spec amendment 7).

## 7. Next increment's entry criteria

INC-01d2 (React host on the engine) can start when this is merged with CI green for the backend, web core,
both hosts, and docs. It needs: an `IndexedDbBoardStore` passing the store contract in a browser; the React
board service on `BoardSync`, mapping its numeric board ids and tabs onto board resources; the one time
`localStorage` migration; signing in through the backend for frontend session behind Vite's proxy, with
the CSRF header; the status indicator from the sync machine; an `ErrorPresenter` component; and the
Playwright demo.
