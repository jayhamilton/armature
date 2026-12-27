# INC-12a: Dragging a gadget shows what moves and where it lands

Spec: [`.work/specs/SPEC-INC-12.md`](../../.work/specs/SPEC-INC-12.md). Branch: `inc/12a-drag-and-drop`, on 11g.

## 1. Goal and vision link

The owner found that dragging in React shows no ghost and does not reveal the target. Serves **deliver anywhere**: the
same clear drag in both hosts.

## 2. What was built

- **Ghost:** a picture of the gadget, with its real content, follows the pointer. In Angular, charts in the ghost used
  to show sample data.
- **Target:** only the column that would take the gadget has a solid border; the others have a thin dashed outline. In
  it, a dashed slot the size of the gadget shows the exact place, and the other gadgets glide aside.
- **Landing:** the gadget lands where the slot is. In React, one dropped on the gadget below it used to go back.
- **`stillGadget`** in `@armature/elements` turns a copied card into a still picture: charts keep what they show, and an
  MCP App is not started a second time.

## 3. Diagrams changed

None.

## 4. Decisions

React keeps dnd-kit; the reasons and the alternatives are in the spec, decision 1.

## 5. Evidence

`drag.spec.ts` (ghost, single target, slot, saved place, order within a column, no move) and `mcp-apps.spec.ts` (no
second app) pass on both hosts, with the rest of the conformance suite.

## 6. Not done and why

- **Moving gadgets with the keyboard:** neither host can. dnd-kit already announces a gadget as draggable with the space
  bar, which does nothing here. It needs a design that works in both hosts.
- **Escape cancels a drag in React only;** the CDK offers no cancel.
- An app starts again when its gadget lands in another column: browsers reload a moved frame.

## 7. Next part's entry criteria

The next part is the owner's to choose.
