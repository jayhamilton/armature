# SPEC-INC-11: A toolbar and a layout panel people can use

Status: **asked for and approved by the owner on 2026-12-26**, who took both recommended options (decisions 1 and 2).

The plan ended with INC-10. The owner then asked for improvements to two parts of the hosts: the toolbar has many
functions and is neither organized nor intuitive, and the Board Layouts panel goes stale and cannot set a row's width.

## Goal and vision outcome

**Deliver anywhere** and **consolidation**: one screen instead of many portals only helps when that screen is easy to
use. Both hosts get the same improvements, proven by the same conformance suite (ADR-0017).

## Split

| Part | Scope | Demo |
| --- | --- | --- |
| **11a** | The Board Layouts panel shows the board as it is now: rows and gadgets added, moved, or removed, by hand or by the assistant, with no reload. Rows no longer overflow the board | Add, lay out, drag, and remove rows with the panel open; its list follows every step |
| 11b | Width per row: each row takes the board's default width, or its own: full, normal, or narrow. API, migration, core's sync, board compositions, both hosts | Two rows on one board, one full width and one narrow, still so after a reload and in another browser |
| 11c | The toolbar in two bars: an app bar (board menu, name, sync, assistant, help, settings, account) and a board bar beside the board's title (state, Add gadget, Layout, one main action, and a menu for the rest) | Every function is found by its label; a person who may only read sees no editing controls |
| 11d | Archive and discard ask first, added at the owner's request after 11c | Cancelling leaves the board as it was; confirming archives it |
| 11e | The user and developer guides, the add a lifecycle skill, and the Angular README name what 11a to 11d changed | No page points at a control or a file that is gone |
| 11f | The READMEs describe the product as it is: new Angular screenshots, a React README in place of the template, corrected root, backend, and packages READMEs | Every link resolves; the commands work from a clean copy |
| 11g | Two intermittent Angular problems: an app gadget's request sent twice, and changes drawn late on a slow machine. Asked for by the owner after 11f | A board refresh leaves a running app alone; Add Row shows the new row's choices at 12 times slower |

Each part is one branch and pull request.

## Scope of 11a

1. **React:** one observable, `boardOnScreen`, holds the board being shown. The board draws it and the layout panel
   derives its rows from it. Changes are saved once, outside React's state updaters.
2. **Angular:** the board announces a change of rows whenever the board on screen changes, gadgets included.
3. **Both:** row grids use fractions, so columns and their gap fit the row; removing a row above the selected one keeps
   the same row selected; the drag handle and layout pictures have accessible names in both hosts.
4. **Tests:** `web/conformance/tests/layout.spec.ts`, run against both hosts.

Out of scope: any change to what a row stores (11b), and to where the panel is opened from (11c).

## Decisions taken

1. **Row widths are presets,** not percentages: consistent, and right on every screen size.
2. **Two bars,** so that what changes the board sits beside the board.
3. **The panel derives, it does not copy** (11a): React's panel kept its own rows and waited for an event the board
   never sent. Sending the event would have fixed the symptom; reading the same board removes the cause.

## Scope of 11g

1. **Angular, redraw:** `RedrawService` marks the root view and Angular's scheduler draws it. It replaces three copies
   of a coalesced `ApplicationRef.tick()`, which draws nothing in a zoneless app unless a view is already marked.
2. **Angular, gadgets:** the board tracks tabs and gadgets by id and rows and columns by place, as React does; the
   gadget host builds a gadget again only when its data changed and the gadget cannot take the change while running.
3. **Angular, layout animation:** kept gadgets need the motion of the change before stopped and cleaned up.
4. **Core:** `mountMcpAppGadget` listens before the view loads, and connects again when its frame moved in the page.
5. **Tests:** `mcp-apps.spec.ts` and `layout.spec.ts` in the conformance suite; `redraw.service.spec.ts` in the host.

Out of scope: keeping an app running while its gadget moves to another column or row, which loads its frame again in
every browser.
