# INC-16a: Colors, type, and the page's frame

Spec: [`.work/specs/SPEC-INC-16.md`](../../.work/specs/SPEC-INC-16.md). Branch: `feat/new-look`.

## 1. Goal and vision link

A board that is pleasant to read all day. This part gives both hosts the look the owner approved in a mockup; the gadgets
and charts, the motion, and the assistant follow in 16b to 16d.

## 2. What was built

- **One file of design values,** `web/hosts/look.css`, for both hosts: before, each kept its own copy. Light and dark.
- **The boards are tabs in the top bar,** with a line that slides to the open one. The rail on the left is gone, and the board
  has its width. When the tabs do not fit they scroll, and **All boards** lists every one. The tabs are buttons: the old list
  could not be reached with the keyboard.
- **The board's title stands above its gadgets,** with its description under it.
- **Plain side panels and settings tables,** and headings in sentence case. The gadget library lost its rainbow edges.
- **In Angular the board is no longer dimmed while a panel is open,** as in React.
- **On a small screen a board's columns stack,** where they used to be squeezed side by side.
- **The sign in page** of the backend follows.

## 3. Diagrams changed

None: no part of the system or its connections changed.

## 4. Decisions

The spec's five, and [ADR-0039](../adr/0039-gsap-moves-the-hosts.md): GSAP is allowed in the hosts. It corrects ADR-0037 and
the plan, which said the hosts did not use it, when both already did.

## 5. Evidence

- The conformance suite in both hosts, 65 tests each, with `board-switcher.spec.ts` new: a board opened with the keyboard,
  fourteen boards of which the last is reached through the menu, and columns that stack.
- `sign-in.e2e.spec.ts` in both hosts with a real backend, and Angular's unit tests.
- Contrast of text, worked out from the colors: at least 4.7 to 1 in light and dark.
- Every picture in the guide and in the first screen's tour was taken again from the running app.

## 6. Not done and why

- **Gadgets, charts, and their labels** still look as before inside their cards: 16b.
- **Nothing new moves yet,** except the line under the tabs: 16c and 16d.
- **The help site** keeps its own look; the owner asked about the apps.

## 7. Next part's entry criteria

16a is merged. 16b needs no decision from the owner: the mockup shows it.
