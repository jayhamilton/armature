# INC-02c2: Both hosts show actions from links

Spec: [`.work/specs/SPEC-INC-02.md`](../../.work/specs/SPEC-INC-02.md), the INC-02c section (02c2),
with decisions 12 to 14 taken under [ADR-0025](../adr/0025-increments-proceed-without-approval.md).
Branch: `inc/02c2-hosts-from-links`, from INC-02c1 (PR #25). INC-02 is complete with this merge.

## 1. Goal and vision link

The plan's INC-02 demo: "UI renders lock, publish, remove, configure from links." Both hosts now
show a board's lifecycle actions only when its links offer them, and make the board read only when
they offer no `configure`. Serves **No assumptions** and the plan's Liskov principle at the UI level:
the same conformance scenarios pass in both hosts, and withholding `arm:lock` on the server removes
the lock control with no UI change.

## 2. What was built

| Piece | Contents |
| --- | --- |
| Core `HostBoardEditing` | Follows the board a host shows, reads its actions and state, fires transitions, and keeps the screen's pause toggle across boards; both hosts wrap it, so the behaviour is written once |
| Toolbars | Publish, Lock, Unlock, Archive, and Discard buttons, each shown only when the board's links offer it, and a "Board state" label (Draft, Published, Locked, Archived) once a server has answered |
| Read only | The gadget library, the layout panel, dragging, and each gadget's configure and remove controls follow the editing machine's `canChange`, so a locked or archived board, or one shared to read, offers nothing to change |
| Pause editing | The hosts' old session "lock" toggle is now **Pause editing** / **Resume editing**: the board editing machine's `guarded` state, on this screen only, so it is no longer confused with locking the board (decision 15) |
| Conformance | `tests/links.spec.ts` (`@links`, 3 scenarios): publish, lock, and unlock from links with a locked board offering nothing to change; no lock control when the server withholds `arm:lock`; pausing changes nothing on the server |
| Skill | `armature-add-lifecycle`: adding a transition from the state to the host control |

## 3. Diagrams changed

None; the board editing state diagram from INC-02c1 describes what the hosts now render.

## 4. Decisions

Decision 15, added to the spec: the hosts' session toggle is renamed "Pause editing", because a
"Lock board" control that only paused this screen would now sit beside the real lock.

## 5. Evidence

- Core: 115 tests pass, including `host-board-editing.test.ts` (3) over the real repository and the
  fake server: publish, lock, and unlock follow the links; a withheld `arm:lock` is never offered;
  the pause survives a board switch and sends nothing.
- React: typecheck and lint clean. Angular: `ng build` succeeds.
- The `@links` scenarios: run by the Web conformance workflow on both hosts, Ubuntu and Windows (no
  browser can run in the build container). GitHub checks: on the pull request.

## 6. Not done and why

- **Delete and share from links in the settings dialog:** the Boards tab still offers delete for every
  board; the server refuses one the person may not delete with `not-permitted`, shown by the sync
  status. Reading each board's `arm:remove` there is a small follow up.
- **Gadget links:** gadgets follow their board's `configure`, the server's own rule (INC-02c1).

## 7. Next increment's entry criteria

INC-02 is complete. The plan's next increment is INC-03; its first step is its spec, read from the
plan's INC-03 section.

Size: about 670 changed lines (core 150, React 130, Angular 140, conformance 90, skill, docs, and this
report 130), under the 1,500 guideline.
