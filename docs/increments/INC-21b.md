# INC-21b: Calmer screens

Spec: [`.work/specs/SPEC-INC-21.md`](../../.work/specs/SPEC-INC-21.md). Branch: `inc/21b-calmer-screens` (on 21a).

## 1. Goal and vision link

**One place to see and act** (SPEC-INC-21): the screens around the boards stop competing with them, and say things in
everyday words.

## 2. What was built (both hosts)

- **Top bar:** the Armature light and dark themes give it the page's own color with a thin line under it (the catalog,
  the backend's copy, core's copy, and `look.css`). Settings and Help are icons with tooltips, the assistant is an
  outlined pill, Synced shows as its cloud alone (its word stays for screen readers; every other status keeps its
  words), and the subtitle stays on the sign in page and in the browser tab but leaves the bar.
- **Cards:** a gadget shows only a subtitle someone wrote, not the one its type came with (core `shownSubtitle`).
- **Add gadget:** titled *Add to this board*, each type with a sentence case name and one line on what it is for (the
  libraries' subtitles, rewritten), without tags or a count (kept in `data-count` for tests).
- **Assistant:** opens with an illustration, *What would you like to know?*, and three things to try that fill the box.
- **Settings in plain words:** every built in setting's label in the four libraries (for example **Names along the
  bottom** for Show X Axis, **Values on the bars** for Show Data Labels); the gadget's panel is titled *Bar chart
  settings* rather than *Configure: Bar Chart*.
- **Docs:** gadget pages, *Choose a theme*, the Application tab, and *Working offline and sync*.

## 3. Diagrams changed

None.

## 4. Decisions

Spec decisions; the subtitle leaves the bar as the owner chose with the first round of changes.

## 5. Evidence

- `type-subtitles.test.ts`: type subtitles, old and new, are left off cards; every built in type in the four libraries
  has its purpose line; titles read as sentences.
- `themes.test.ts` (unchanged) checks the catalog against `look.css`; `ThemeCatalogTest` checks the backend's copy.
- Conformance: the subtitle test now checks the bar shows the title alone; the assistant test chooses a thing to try;
  the capabilities test counts the library through `data-count`.

## 6. Not done and why

- The Report theme and board illustrations are 21c.

## 7. Next entry criteria

21b merged with every check green.
