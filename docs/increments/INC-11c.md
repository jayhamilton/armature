# INC-11c: A toolbar in two bars

Spec: [`.work/specs/SPEC-INC-11.md`](../../.work/specs/SPEC-INC-11.md). Branch: `inc/11c-toolbar`.

## 1. Goal and vision link

The toolbar was one row of up to twelve unlabeled icons, app and board functions mixed. Now what concerns the app is at
the top, and what concerns the board is beside the board's name. Serves **consolidation**: one screen in place of many
only helps when people find what they need on it.

## 2. What was built

| Where | What it holds |
| --- | --- |
| App bar | Board menu, name, sync status, **Assistant**, **Settings** (was "Board settings"), **Help**, and an **Account** menu with dark mode and **Log out** |
| Board bar, beside the title | The board's state, **Add gadget** (was "Gadget library"), **Layout**, one main button, and **More board actions** (⋮) |
| Main button | The likely next step the board offers: **Publish** or **Unlock**. While editing is paused, **Resume editing** |
| ⋮ menu | Pause editing, then the other transitions the board offers. Hidden when there are none |
| Core `boardCommands` | Decides all of that from the board's links, once, for both hosts |

Buttons have words, and shrink to their icons (keeping their accessible names) on screens up to 900 pixels wide. The
first run tour has new pictures and words, and the help pages name the new places.

## 3. Diagrams changed

None.

## 4. Decisions

1. **Resume editing is always in sight** while paused, not in the menu: a person who paused must see the way back.
2. **Lock, archive, and discard are in the menu.** They are rarer, and archive and discard cannot be undone.

## 5. Evidence

- Conformance on both hosts: `toolbar.spec.ts` (labels, account menu, a 600 pixel screen) and `links.spec.ts`, which
  now checks exactly what the menu offers in each state.
- Core: `board-commands.test.ts`. Angular's unit tests and production build pass.

## 6. Not done and why

- Archive and discard still act at once, with no confirmation, as before. Asking first is a product decision.

## 7. Next part's entry criteria

INC-11 is complete. The next increment is the owner's to choose.
