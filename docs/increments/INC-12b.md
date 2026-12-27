# INC-12b: Moving gadgets with the keyboard

Spec: [`.work/specs/SPEC-INC-12.md`](../../.work/specs/SPEC-INC-12.md). Branch: `inc/12b-keyboard-moving`, on 12a.

## 1. Goal and vision link

12a left two gaps, and the owner asked for both: no host could move a gadget with the keyboard, and Escape cancelled a
drag only in React. Serves **deliver anywhere**: everyone can arrange a board, in either host.

## 2. What was built

- **Keyboard:** each gadget's icon is now its **Move** button. Space or Enter picks the gadget up, the arrow keys move
  the slot, also into other rows, and Space or Enter drops it. The focus stays with the gadget. A screen reader hears
  the instructions and every place.
- **Escape** cancels a move with the keyboard or the pointer, in both hosts.
- **Closed side panels** are hidden, so Tab no longer reaches into them. In Angular this was the library only. It
  pulled the page aside.
- **Core** holds the rules, so the hosts cannot drift apart.

## 3. Diagrams changed

None.

## 4. Decisions

In the spec: one move button instead of the whole header, and the gadget stays in place until it is dropped.

## 5. Evidence

`gadget-move.test.ts` in core. `drag.spec.ts` covers the keyboard, the focus, the announcements, and Escape on both
hosts; the rest of the conformance suite passes with it.
The shared steps that add a gadget no longer depend on how fast the library slides and draws.

## 6. Not done and why

- **Rows in the layout panel** still need a pointer. In React their handles also announce keys that do nothing.
- The CDK cannot cancel a drag, so in Angular the ghost is sent back to where it was picked up and let go there.

## 7. Next part's entry criteria

The next part is the owner's to choose.
