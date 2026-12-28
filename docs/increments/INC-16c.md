# INC-16c: Motion, and reading across charts

Spec: [`.work/specs/SPEC-INC-16.md`](../../.work/specs/SPEC-INC-16.md). Branch: `feat/look-motion`.

## 1. Goal and vision link

Motion that explains a change: where a gadget went, and which value is new. And one question, what happened that day, read
from every chart at once.

## 2. What was built

- **React's gadgets move to their new places** when a row, a layout, or the width changes, as Angular's did. Before, they jumped.
- **Pointing at a day or a name on one chart reads it on every other** that has it: a line through line charts, the bar or
  slice marked, and the value in the gadget's header.
- **Any gadget opens full size,** with its new first button, and goes back with that button, Escape, or a click beside it. It
  works on a locked board. The gadget is not moved in the page, so an app in it keeps running.
- **A figure that changed lights up** for a moment, in a Statistic and a Number Card.

## 3. Diagrams changed

None.

## 4. Decisions

- **The shared elements still do not use GSAP** (ADR-0039). A figure lighting up is the browser's own animation, and a host
  gives `toggleFull` its way of moving a card.
- **A popover for full size,** which the browser shows above everything without moving the gadget in the page.
- **The chart pointed at keeps its tooltip;** the others use their headers. Its own header holds its buttons at that moment.

## 5. Evidence

- The conformance suite in both hosts, 74 passed and 2 skipped in each, six of them new in `motion.spec.ts`. One follows a
  gadget through every frame of a layout change.
- **That test found three faults,** each seen failing before it was fixed: in Angular, nearly every gadget was cut off during
  the move and lower rows jumped the last part; in React, as first written, lower rows went the wrong way. The Angular ones
  were there before this increment.

## 6. Not done and why

- **Charts match by the exact name,** so `Dec 8` and `2026-12-08` are not read together.
- **Reading across needs a pointer.** With the keyboard or a screen reader, a chart is still only its title.
- **A table's changed cells** do not light up.

## 7. Next part's entry criteria

None from the owner.
