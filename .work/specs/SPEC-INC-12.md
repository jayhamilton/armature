# SPEC-INC-12: Dragging gadgets

Status: **asked for by the owner on 2026-12-26.** React showed no ghost of the dragged gadget and did not mark where it
would land. The owner also asked whether React needs a different library.

## Goal and vision outcome

**Deliver anywhere** and **consolidation**: arranging a board is how a person makes it their own, so it must show what
will happen before it happens, and the same way in every host.

## Scope of 12a

1. **Both hosts:** a ghost with the gadget's real content; one marked column; a slot the size of the gadget where it
   lands; what is shown is where it lands. The same colors and borders in light and dark.
2. **React:** the slot follows the pointer across columns; a gadget dropped on the one below it changes places with it.
3. **Angular:** the ghost no longer shows a chart's sample data; only the target column is marked.
4. **Elements:** `stillGadget` makes a copied card a still picture, shared by the hosts.
5. **Tests:** `web/conformance/tests/drag.spec.ts`, and one in `mcp-apps.spec.ts`.
6. **Docs:** the help page on moving a gadget.

Out of scope: dragging from the library onto the board, moving gadgets with the keyboard, and the rows in the layout
panel, which already move under the pointer.

## Decisions taken

1. **React keeps dnd-kit.** What was missing is in it (`DragOverlay`, custom collision detection) and was not used.
   Pragmatic drag and drop uses the browser's own dragging, which gives less control over the ghost; hello-pangea/dnd
   moves the live gadget between columns, which would restart it on the way. Either is also a new dependency.
2. **The live gadget does not move until it is dropped** (React). Moving it on every step would read its data again, and
   restart an app, each time it crossed a column.
3. **Outside every column, the last slot stays,** as the CDK does.

## Scope of 12b

Asked for by the owner after 12a: moving gadgets with the keyboard, and Escape to cancel a drag in Angular too.

1. **Core:** `gadget-move.ts` holds the rules both hosts share: slots, steps, the move, and the words read out.
2. **Both hosts:** the gadget's icon is a button named *Move* and the gadget's title. Space or Enter picks up and
   drops, arrow keys move the slot, Escape or leaving the button cancels, and each step is announced.
3. **Angular:** Escape cancels a drag with the pointer.
4. **Closed panels (added while building):** Tab could reach into closed side panels and pull the page aside. They
   are now hidden once closed, in both hosts.
5. **Tests:** `gadget-move.test.ts` in core, and four in `drag.spec.ts`. The shared steps wait for the library.

Out of scope: moving rows in the layout panel with the keyboard.

4. **Decision: one move button, not the whole header.** React's header claimed to be a button while holding four real
   ones, which screen readers handle badly.
5. **Decision: the gadget stays where it is until dropped,** faded, so the focus and a running app are kept.
