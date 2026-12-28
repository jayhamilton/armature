# INC-17a: Status colors and the theme catalog

Spec: [`.work/specs/SPEC-INC-17.md`](../../.work/specs/SPEC-INC-17.md). Branch: `inc/17a-theme-catalog`.

## 1. Goal and vision link

The owner chose whole-app themes (SPEC-INC-17). This part lays the ground with no visible change: the list of themes,
the checks that keep each one readable, and status colors that no theme can change.

## 2. What was built

- **Status colors of their own.** A Statistic's *Success*, *Warning*, *Danger*, and *Info* themes used the subject
  colors 4, 2, and 1 and the error color. They now use `--app-status-good`, `-warning`, `-bad`, and `-info`, set once
  for light and once for dark in `look.css`, with today's values, so nothing looks different and no theme can turn
  *Success* another color.
- **The catalog,** `contracts/themes/themes.json`, with the five themes the owner approved: Armature dark (the
  default), Armature light, Light, Corporate, and Cosmic. Each has a mode and a value for every color the hosts draw
  with, plus the logo's color and the cards' corner radius, which `look.css` now names too (`--app-logo`,
  `--app-card-radius`) so a theme can set them.
- **In `@armature/core`:** `ThemeRegistry` (a Strategy registry by id, with `themeOf` falling back to Armature dark for
  an unknown id), `themeStyle` (a theme as `--app-*` variables), and `readabilityProblems`.
- **Readability checks** on every theme: text and secondary text on the page and on cards, top bar text, text on a
  brand button, and brand text on a brand tint at 4.5 to 1; neighboring chart colors at least 8 apart (OKLab, times
  100) under simulated protan, deutan, and tritan vision. All five pass.
- **One source of truth:** core's copy of the catalog, `contracts/themes/themes.json`, and `look.css` are checked
  against one another, so Armature light and dark are exactly today's two looks.

## 3. Diagrams changed

None.

## 4. Decisions

- **Core keeps a copy of the catalog as TypeScript,** because its build cannot import a file outside `src`. A test
  compares the copy with the contract, as the plan says; the backend reads the contract in 17c.
- **Status colors keep today's values,** not the mockup's, so this part changes nothing on screen.
- **Purple and Teal stay theme colors:** they are decoration, not meaning.

## 5. Evidence

- `@armature/core`: 216 tests pass, 10 of them new in `theme/themes.test.ts`; the pattern catalog lists
  `ThemeRegistry`.
- `@armature/elements`: 35 tests pass, one new for the status colors.
- The core workflow now also runs when `contracts/themes/` or `web/hosts/look.css` changes.

## 6. Not done and why

- No host applies a theme yet, and there is no Appearance panel: that is 17b.
- The theme is not saved on the server: 17c.

## 7. Next part's entry criteria

None: 17b starts from this catalog.
