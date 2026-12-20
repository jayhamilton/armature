# INC-01d2: The React host on the local first engine

Spec: [`.work/specs/SPEC-INC-01d.md`](../../.work/specs/SPEC-INC-01d.md), the 01d2 row of "INC-01d2 and
after", with decisions 8 to 11 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md).
Branch: `inc/01d2-react-local-store`, from `main` at `b38af7b` (INC-01d1 merged, PR #17).

## 1. Goal and vision link

Move the React host's boards off the single `localStorage` blob and onto the engine INC-01d1 built, without
changing a screen: every board change now goes through `BoardSync`, the copies and the outbox live in
IndexedDB, and boards the old version saved are moved in on first start. There is no backend yet (01d3),
so the engine is standalone, but the outbox already holds every change made here, ready to be sent once the
host signs in. Serves **Deliver anywhere**: the board on screen is now the same thing the server will hold.

## 2. What was built

### Core

| Piece | Contents |
| --- | --- |
| `IndexedDbBoardStore` | The second `BoardStore` adapter: copies keyed by board id, the outbox by an auto incremented `seq` with an index by board |
| `changeRowLayout` | A ninth change kind: `PATCH /board/{id}/row/{rowId}`; gadgets in columns the new layout lacks go to the bottom of its last column, as on the server |
| `host-boards.ts` | `numberOf` and `uuidFor` (a board's or gadget's number on screen is the first 52 bits of its UUID); `toHostBoard` (a copy as the hosts' `IBoard`); `gadgetProperties` (a gadget kept whole in `properties.gadget`); `replaceRows` (a layout change or drag and drop as the fewest board changes); `migrateLegacyBoards` |
| `BoardSync` | `createBoard` and `placeGadget` take ids the caller chose, which the migration uses to keep numbers |

### React host

- `SyncedBoardRepository` replaces `LocalStorageBoardRepository` behind the same `IBoardRepository`, so
  every component is unchanged; `BoardService` changes one import, and `saveNewGadgetToBoard` adds the
  gadget at once (see Evidence). Writes run one after another and
  every read waits for them (decision 11).
- Tabs, the last selected board, and the order of the board list stay in this browser, in a small
  `boardPreferences` entry (decision 9).
- On first start the old `boardCollection` blob is moved in, keeping every board's and gadget's number, and
  removed only once every board is in. A browser that refuses IndexedDB gets an in memory store for the
  visit.

### Conformance suite

`local-boards.spec.ts`: a board and its gadget survive a reload; boards an earlier version kept in
`localStorage` appear after the upgrade, and the old blob is gone.

## 3. Diagrams changed

None. The *board sync* sequence from INC-01d1 still describes the engine; the hosts' part arrives with the
backend in 01d3.

## 4. Decisions

- SPEC-INC-01d decisions 8 to 11 (numbers from UUIDs, preferences stay in the browser, gadgets kept whole,
  writes serialized). Recorded in the spec; ADR-0027 still covers the protocol.
- The rest of 01d split again: 01d3 React syncs with the backend, 01d4 Angular, 01d5 the user guide.

## 5. Evidence

- `web/packages/core`: `npm test`, **84 tests, 0 failures** (80 before), including `host-boards.test.ts`
  (numbers, the mapping, the migration with tabs, and drag and drop and layout changes as board changes)
  and a row layout change synced through the fake server. `npm run catalog:check` passes.
- React host: `tsc -b` and `npm run build` pass.
- **Conformance suite, in CI** (this environment cannot download a browser for Playwright): all 13
  scenarios, the 11 existing ones and the 2 new ones, pass on Linux and Windows in the Web conformance
  workflow. Its first run caught one real fault: `BoardService.saveNewGadgetToBoard` added the gadget inside
  a read of the board, so the read back that follows it ran first and the new gadget did not show until the
  next read. It now chooses the column from the board on screen and adds the gadget at once.

## 6. Not done and why

- **No backend yet:** sign in, sending the outbox, the status indicator, and drawing problems are 01d3. Until
  then the outbox keeps every change made in the browser; 01d3 sends it when the person signs in, which is
  how boards made before signing in reach the server.
- **The IndexedDB adapter has no node test;** it is checked in a real browser by the conformance suite
  (SPEC-INC-01d, decision 6).
- **Angular host:** unchanged, still on `localStorage` (01d4).

## 7. Next increment's entry criteria

INC-01d3 can start when this is merged with the conformance suite green. It needs: Vite's proxy for the
backend paths, sign in through `/oauth2/authorization/armature`, `BoardApi` with the CSRF header, the sync
machine driving a status indicator, an `ErrorPresenter` component offering reload and reapply, a board
resource stub in the conformance suite (from core's `FakeBoardServer`), and the two browser demo.
