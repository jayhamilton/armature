# INC-16b: Gadgets and charts

Spec: [`.work/specs/SPEC-INC-16.md`](../../.work/specs/SPEC-INC-16.md). Branch: `feat/look-gadgets`.

## 1. Goal and vision link

The owner asked for a more refined look with more color. This part gives each subject on a board a color of its own, and takes
away what is on a card but says nothing.

## 2. What was built

- **A color for each subject.** It comes from the gadget's title, so it stays the same when gadgets are moved or removed, and
  on every board. A Statistic's *Theme* still wins; its default is now called *By its title*. Single figures and notes have a
  tint over the whole card.
- **Charts** draw a chart of one thing in its color and several things in five fixed ones, with thin grid lines, short axis
  numbers (20K), and colors that follow dark mode at once. Dark mode's chart text was hard to read before.
- **No labels that say nothing:** *Legend*, *Category*, *Value*, *Time*, *X*, and *Y* come with a new gadget and are not
  drawn, on boards that have them already too. One thing has no legend.
- **A gadget's buttons appear** when it is pointed at or reached with the keyboard, and stay on a touch screen, where they
  used to cover the title of every card.
- **Shorter cards:** 280 pixels for a chart, 120 for a figure; a note is as tall as its words, up to 380.
- **One stylesheet for the card,** `web/hosts/gadget-card.css`, in place of one in each host.
- **Loading** shows a moving line in the gadget's color, and an empty note says how to write in it.

## 3. Diagrams changed

None.

## 4. Decisions

- **Five colors, then the same ones fainter.** They were checked for people who see colors differently: neighbors in the order
  differ by at least 9.9 (OKLab, times 100; 8 is the target). Gold has less contrast on white than 3 to 1, so it is never the
  only sign: names stand beside or under every mark.
- **Bars have one color.** A color for each bar said the same as the name under it, and changed when the order did.
- **The color is not a setting,** except for the Statistic, which had one.

## 5. Evidence

- The conformance suite in both hosts, 68 passed and 2 skipped in each. `gadget-card.spec.ts` is new: the buttons with the
  pointer, the keyboard, and on a small screen, and a chart drawn again for dark mode.
- Unit tests of the elements, with `gadget-look.test.ts` new.
- One test changed: the one that counts how visible gadgets are looked at the *Configure* button, which is now hidden until
  the gadget is pointed at. It looks at the *Move* button instead.
- The guide's pictures were taken again.

## 6. Not done and why

- **Two titles can share a color:** there are five, and a board can have more gadgets than that.
- **Gradient Fill, Show Data Labels, and Show Timeline** have had no effect since INC-04d, and still have none.
- **The backend's MCP App pages** (a chart, a board summary) keep their purple look: they are shown in other apps as well.
- **The value under the pointer in the card's header,** the same day on every chart, is 16c, as the spec says.

## 7. Next part's entry criteria

None from the owner: the mockup shows the motion of 16c.
