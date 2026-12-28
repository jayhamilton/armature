# SPEC-INC-16: A new look

Status: **approved by the owner on 2026-12-27,** from a mockup they had revised twice: a first one was "too bold, cartoonish",
a second one needed more color, and then brighter color.

## Goal and vision outcome

A board that is pleasant to read all day: calm around the data, color where it says something, and motion that shows what
changed.

## Parts

| Part | What |
| --- | --- |
| 16a | Colors, type, and the page's frame: one file of design values for both hosts, light and dark; the boards as tabs in a deep blue top bar; the board's title above its gadgets; plain side panels; columns that stack on a small screen |
| 16b | Gadgets and charts: buttons that appear when needed, readable titles, chart colors by subject, no filler labels, empty and loading states |
| 16c | Motion and dragging: gadgets move to their new places, one reading line across a board's charts, changed values |
| 16d | The assistant: what it writes and builds is seen to arrive |

## Decisions taken

1. **One file, `web/hosts/look.css`,** holds the values both hosts used to repeat. MUI and Angular Material get the same ones,
   written out, because each works out further shades from them.
2. **The boards move from a rail on the left to tabs in the top bar.** The board gets the rail's width. When the tabs do not
   fit they scroll, and a menu lists every board.
3. **Blue text is a darker blue than blue buttons.** The buttons' blue on a tint has a contrast of 4.0 to 1, below the 4.5
   that text needs.
4. **GSAP is allowed in the hosts** (ADR-0039). The look is Armature's own, not the GSAP site's.
5. **Panels no longer dim the board in Angular,** as in React: what the assistant or a setting changes is on the board.

## Out of scope

The help site and its landing page, and themes a person can choose beyond light and dark.

## Tests

The conformance suite in both hosts, `board-switcher.spec.ts` for the tabs and the small screen, `gadget-card.spec.ts` for
the card and its charts, `motion.spec.ts` for what moves, full size, and reading across charts, and the guide's pictures
taken again.
