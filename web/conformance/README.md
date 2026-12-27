# Host conformance suite

One Playwright suite, run unchanged against every Armature UI host. If a host passes, it behaves
like the others for everything the suite covers. This is the plan's Liskov principle at the UI
level: any host can stand in for any other.

## Rules

- **Roles and accessible names only.** Tests find elements the way a screen reader does
  (`getByRole('button', { name: 'Choose an icon' })`), never by CSS class or framework markup.
- **Fix the host, not the test.** When a scenario passes on one host and not another, add the
  missing accessible name or role to the failing host. A test never branches on which host it is
  running against.
- **Boards live in IndexedDB** (INC-01d2): each test's browser context starts with an empty
  database, and `local-boards.spec.ts` checks that boards survive a reload and that boards an earlier
  version kept in `localStorage` are moved in.
- **Syncing with the board resources** (INC-01d3): `support/board-server-stub.ts` answers a browser
  context's `/board` and `/gadgetInstance` requests from core's in memory `FakeBoardServer` (built
  into `web/packages/core/dist`), so a scenario can run two browsers against one server. These
  scenarios are tagged `@sync`, and both hosts pass them (Angular since INC-01d4b).
- **Actions from links** (INC-02c2): with `server.offersLinks`, the fake sends `_links` and accepts
  transitions as the backend does; `server.withheld` leaves a relation out. `tests/links.spec.ts`
  (tagged `@links`) checks that a host shows publish, lock, unlock, and archive only when the links
  offer them, and that a locked board offers nothing to change.
- **One end to end scenario needs the real backend:** `tests/sign-in.e2e.spec.ts` signs in through
  Armature's issuer and is skipped unless `ARMATURE_E2E_BACKEND` is set. The "Sign in end to end"
  workflow starts the backend and each host and runs it.
- **No backend needed** otherwise. `support/backend-stub.ts` answers calls to `http://localhost:8080` in
  memory, per test, and `support/agent-stub.ts` answers `/api/agent/chat` with an AG-UI event
  sequence from `fixtures/agui/`, so no model is needed either. Static assets (`library.json`,
  illustrations) come from the host itself.

## Run it

Start a host, then point the suite at it with `ARMATURE_HOST_URL` (default
`http://localhost:4173`).

```bash
# React (the reference host)
cd web/hosts/react && npm ci && npm run build && npx vite preview --port 4173

# Angular (port 4300 and the backend proxy are in angular.json)
cd web/hosts/angular && npm ci && npx ng serve

# The suite
cd web/conformance && npm ci && npx playwright install chromium
ARMATURE_HOST_URL=http://localhost:4173 npm test
ARMATURE_HOST_URL=http://localhost:4300 npm test
```

`npm run typecheck` checks the suite's TypeScript.

## Layout

| Path | What it holds |
| --- | --- |
| `tests/*.spec.ts` | Scenarios, grouped by the increment that introduced them |
| `support/host.ts` | Shared steps (log in, create a board, add and configure a gadget) |
| `support/backend-stub.ts` | The in memory backend stand in |
| `support/board-server-stub.ts` | The board resources from core's `FakeBoardServer`, a second browser, the sync status indicator |
| `support/agent-stub.ts` | Streams a fixture as the assistant's reply, and records what the host sent |
| `fixtures/agui/*.json` | AG-UI event sequences in the shape armature-ms sends (run, text, ui parts, finish or error) |

The user guide's pictures are taken from here too, apart from the suite: see [`guide/`](guide/README.md).

## Add a scenario

1. Write it against one host with role and name selectors, reusing the steps in `support/host.ts`.
2. Run it against every host. Where it fails, fix that host's accessibility, not the test.
3. If it needs a backend call, extend `stubBackend` rather than mocking inside the test. For an
   assistant reply, add a fixture to `fixtures/agui/` and pass its name to `stubAgentChat`.

## Scenarios

| Scenario | Since |
| --- | --- |
| A board icon chosen in Settings shows in the board list | INC-00d |
| Markdown typed in the Text gadget editor renders in its preview | INC-00d |
| An illustration picked for the Illustration gadget is shown on the board | INC-00d |
| Endpoints can be created, edited, and deleted in Settings | INC-00d |
| A gadget's data source is picked from the datasets it can draw | INC-00d, INC-14b |
| A dataset is made, changed, and deleted by picking from what a service answers | INC-14b |
| A streamed reply appears in full and the typing indicator clears | INC-00e |
| A gadget suggestion adds the gadget with the title the model chose | INC-00e |
| The board list switches to the board picked | INC-00e |
| Move and remove act on the gadget whose title matches; an unmatched title changes nothing | INC-00e |
| A row is added; a layout change for a row that does not exist changes nothing | INC-00e |
| A run error shows the error reply and the assistant can be asked again | INC-00e |
| A board created in one browser appears in another | INC-01d3 |
| Edits made offline wait, then sync when the connection is back | INC-01d3 |
| A board changed elsewhere is a conflict resolved by reapplying | INC-01d3 |
| A backend that asks for sign in is offered on the login page | INC-01d3 |
| A person signs in through the real backend and their board reaches another browser (end to end) | INC-01d3 |
